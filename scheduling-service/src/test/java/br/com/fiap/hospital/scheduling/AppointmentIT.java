package br.com.fiap.hospital.scheduling;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static br.com.fiap.hospital.scheduling.support.TestTokens.*;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.infrastructure.messaging.kafka.AnnouncementPublisherKafka;
import br.com.fiap.hospital.scheduling.infrastructure.messaging.rabbitmq.AnnouncementPublisherRabbit;
import br.com.fiap.hospital.scheduling.adapter.datasource.IDeliveryDataSource;
import br.com.fiap.hospital.scheduling.support.TestKeys;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(classes = SchedulingServiceApplication.class, properties = "spring.profiles.active=local")
class AppointmentIT {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        TestKeys.register(properties);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired IDeliveryDataSource deliveries;
    @MockitoBean AnnouncementPublisherKafka kafka;
    @MockitoBean AnnouncementPublisherRabbit rabbit;

    static final String BASE = "/api/v1/appointments";
    static final String DOCTOR = "b1000000-0000-4000-8000-000000000001";
    static final String FIRST = "\"1\"";
    static final String SECOND = "\"2\"";
    static final String SLOT = "2099-01-01T10:00:00Z";
    static final String MOVE = "{\"scheduledAt\":\"2099-01-02T10:00:00Z\"}";
    static final String NOTES = "{\"notes\":\"Retorno em 30 dias\"}";
    static final String BODY = """
            {"patientId":"%s","doctorId":"%s","scheduledAt":"%s","reason":"Teste"}
            """.formatted(PATIENT_MARIA, DOCTOR, SLOT);

    @BeforeEach
    void clean() {
        db.execute("TRUNCATE appointment, encounter, published_event, event_delivery");
    }

    ResultActions send(MockHttpServletRequestBuilder request, String token, String body, String tag) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (tag != null) request.header("If-Match", tag);
        if (body != null) request.contentType("application/json").content(body);
        return mvc.perform(request);
    }

    String create(String token) throws Exception {
        return send(post(BASE), token, BODY, null).andExpect(status().isCreated())
                .andExpect(header().string("ETag", FIRST)).andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andReturn().getResponse().getHeader("Location");
    }

    int events() {
        return db.queryForObject("SELECT count(*) FROM published_event", Integer.class);
    }

    void reject(String body, String token, int code) throws Exception {
        int before = events();
        send(post(BASE), token, body, null).andExpect(status().is(code))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        assertThat(events()).isEqualTo(before);
    }

    @Test void F2_CA1_nurseSchedules() throws Exception {
        assertThat(create(nurse())).startsWith(BASE + "/");
        assertThat(events()).isOne();
        assertThat(db.queryForObject("SELECT count(*) FROM event_delivery", Integer.class)).isEqualTo(2);
    }
    @Test void F2_CA2_doctorSchedules() throws Exception { create(doctor()); }
    @Test void F2_CA3_busySlot() throws Exception { create(nurse()); reject(BODY, doctor(), 409); }
    @Test void F2_CA4_past() throws Exception { reject(BODY.replace(SLOT, Instant.EPOCH.toString()), doctor(), 400); }
    @Test void F2_CA5_missingPatient() throws Exception { reject(BODY.replace(PATIENT_MARIA.toString(), UUID.randomUUID().toString()), nurse(), 404); }
    @Test void F2_CA6_missingDoctor() throws Exception { reject(BODY.replace(DOCTOR, UUID.randomUUID().toString()), nurse(), 404); }
    @Test void F2_CA7_longReason() throws Exception { reject(BODY.replace("Teste", "x".repeat(501)), nurse(), 400); }
    @Test void F2_CA8_patientDenied() throws Exception { reject(BODY, patient(), 403); }
    @Test void F2_CA9_missingToken() throws Exception { reject(BODY, null, 401); }
    @Test void F2_CA10_read() throws Exception {
        var path = create(nurse());
        for (String token : new String[]{doctor(), nurse()}) {
            send(get(path), token, null, null).andExpect(status().isOk()).andExpect(header().string("ETag", FIRST))
                    .andExpect(jsonPath("$.registeredByUserId").value(NURSE_USER.toString()));
        }
    }
    @Test void F2_CA11_patientDeniedRead() throws Exception {
        send(get(create(nurse())), patient(), null, null).andExpect(status().isForbidden());
    }
    @Test void F2_CA12_missingAppointment() throws Exception {
        send(get(BASE + "/" + UUID.randomUUID()), doctor(), null, null).andExpect(status().isNotFound());
    }
    @Test void F2_CA13_rollback() throws Exception {
        db.execute("ALTER TABLE event_delivery ADD CONSTRAINT fail_test CHECK (channel <> 'KAFKA')");
        try {
            send(post(BASE), nurse(), BODY, null).andExpect(status().isInternalServerError());
            assertThat(events()).isZero();
            assertThat(db.queryForObject("SELECT count(*) FROM appointment", Integer.class)).isZero();
        } finally {
            db.execute("ALTER TABLE event_delivery DROP CONSTRAINT fail_test");
        }
    }
    @Test void F2_CA14_retryOnlyFailedChannel() throws Exception {
        create(nurse());
        deliveries.drain("KAFKA", e -> { throw new IllegalStateException(); });
        deliveries.drain("RABBITMQ", e -> {});
        assertThat(db.queryForList("SELECT channel FROM event_delivery WHERE status='PENDING'", String.class))
                .containsExactly("KAFKA");
        deliveries.drain("KAFKA", e -> {});
        assertThat(db.queryForObject("SELECT count(*) FROM event_delivery WHERE status='PUBLISHED'", Integer.class)).isEqualTo(2);
    }
    @Test void F2_CA15_originalAuthor() throws Exception {
        create(nurse());
        assertThat(db.queryForObject("SELECT payload #>> '{registeredBy,role}' FROM published_event", String.class)).isEqualTo("NURSE");
    }

    @Test void F3_CA1_nurseReschedules() throws Exception {
        send(patch(create(nurse())), nurse(), MOVE, FIRST).andExpect(status().isOk()).andExpect(header().string("ETag", SECOND));
        assertThat(events()).isEqualTo(2);
    }
    @Test void F3_CA2_changeDoctor() throws Exception {
        UUID other = UUID.randomUUID();
        db.update("""
                INSERT INTO doctor(id,name,crm,specialty,created_at,last_updated_at,created_by,last_updated_by)
                VALUES (?, 'Teste', ?, 'Clínica', now(), now(), 'test', 'test')
                """, other, other.toString().substring(0, 12));
        send(patch(create(nurse())), nurse(), "{\"doctorId\":\"" + other + "\"}", FIRST)
                .andExpect(status().isOk()).andExpect(jsonPath("$.doctorId").value(other.toString()));
    }
    @Test void F3_CA3_doctorReschedules() throws Exception {
        send(patch(create(nurse())), doctor(), MOVE, FIRST).andExpect(status().isOk());
    }
    @Test void F3_CA4_conflict() throws Exception {
        String path = create(nurse());
        send(post(BASE), doctor(), BODY.replace("01-01", "01-02"), null).andExpect(status().isCreated());
        send(patch(path), nurse(), MOVE, FIRST).andExpect(status().isConflict());
        assertThat(events()).isEqualTo(2);
    }
    @Test void F3_CA5_past() throws Exception {
        send(patch(create(nurse())), nurse(), MOVE.replace("2099","2000"), FIRST).andExpect(status().isBadRequest());
    }
    @Test void F3_CA6_nurseDenied() throws Exception {
        send(post(create(nurse()) + "/encounter"), nurse(), NOTES, FIRST).andExpect(status().isForbidden());
    }
    @Test void F3_CA7_doctorRecords() throws Exception {
        String path = create(nurse());
        send(post(path + "/encounter"), doctor(), NOTES, FIRST).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED")).andExpect(header().string("ETag", SECOND));
        assertThat(db.queryForObject("SELECT payload->>'notes' FROM published_event WHERE version=2", String.class))
                .isEqualTo("Retorno em 30 dias");
    }
    @Test void F3_CA8_patientDenied() throws Exception {
        String path = create(nurse());
        send(post(path + "/encounter"), patient(), NOTES, FIRST).andExpect(status().isForbidden());
        send(patch(path), patient(), MOVE, FIRST).andExpect(status().isForbidden());
    }
    @Test void F3_CA9_emptyNotes() throws Exception {
        send(post(create(nurse()) + "/encounter"), doctor(), "{}", FIRST).andExpect(status().isBadRequest());
    }
    String cancel() throws Exception {
        String path = create(nurse());
        send(post(path + "/cancellation"), nurse(), "{\"cancellationReason\":\"Viagem\"}", FIRST)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(header().string("ETag", SECOND));
        return path;
    }
    @Test void F3_CA10_cancel() throws Exception {
        cancel();
        assertThat(db.queryForObject("SELECT payload->>'cancellationReason' FROM published_event WHERE version=2", String.class)).isEqualTo("Viagem");
    }
    @Test void F3_CA11_reuse() throws Exception { cancel(); create(nurse()); }
    @Test void F3_CA12_patientDeniedCancel() throws Exception {
        send(post(create(nurse()) + "/cancellation"), patient(), "{}", FIRST).andExpect(status().isForbidden());
    }
    @Test void F3_CA13_cancelled() throws Exception {
        send(patch(cancel()), doctor(), MOVE, SECOND).andExpect(status().is(422));
    }
    @Test void F3_CA14_completed() throws Exception {
        String path = create(nurse());
        send(post(path + "/encounter"), doctor(), NOTES, FIRST).andExpect(status().isOk());
        send(patch(path), doctor(), MOVE, SECOND).andExpect(status().is(422));
        send(post(path + "/cancellation"), doctor(), "{}", SECOND).andExpect(status().is(422));
        assertThat(events()).isEqualTo(2);
    }
    @Test void F3_CA15_cancelledEncounter() throws Exception {
        send(post(cancel() + "/encounter"), doctor(), NOTES, SECOND).andExpect(status().is(422));
    }
    @Test void F3_CA16_concurrentEdits() throws Exception {
        String path = create(nurse());
        race(() -> send(patch(path), doctor(), MOVE, FIRST), 200, 412);
        assertThat(events()).isEqualTo(2);
    }
    @Test void F3_CA17_precondition() throws Exception {
        String path = create(nurse());
        send(patch(path), doctor(), MOVE, null).andExpect(status().is(428));
        send(post(path + "/cancellation"), doctor(), "{}", null).andExpect(status().is(428));
        send(post(path + "/encounter"), doctor(), NOTES, null).andExpect(status().is(428));
        assertThat(events()).isOne();
    }
    @Test void simultaneousSchedules() throws Exception {
        race(() -> send(post(BASE), nurse(), BODY, null), 201, 409);
        assertThat(events()).isOne();
    }
    void race(Callable<ResultActions> request, int ok, int conflict) throws Exception {
        var gate = new CyclicBarrier(2);
        Callable<Integer> task = () -> {
            gate.await(10, TimeUnit.SECONDS);
            return request.call().andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(task);
            var b = pool.submit(task);
            assertThat(java.util.List.of(a.get(), b.get())).containsExactlyInAnyOrder(ok, conflict);
        }
    }
    @Test void sixOperations() throws Exception {
        var result = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
        var paths = tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(result.getResponse().getContentAsString()).get("paths");
        int count = 0;
        for (var path : paths) count += path.size();
        assertThat(count).isEqualTo(6);
    }
}
