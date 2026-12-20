package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.scheduling.adapter.datasource.data.UserData;
import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.support.TestKeys;

/** Leitura por login contra a V1 real: o mapeamento valida, o perfil vem junto (data-model.md). */
@Testcontainers
@SpringBootTest(classes = SchedulingServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class UserDataSourceJpaIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @Autowired
    UserDataSourceJpa users;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        TestKeys.register(properties);
    }

    @Test
    void readsUserWithStoredRole() {
        UserData data = users.findByLogin("dr.house").orElseThrow();

        assertThat(data.id()).isEqualTo(UUID.fromString("d1000000-0000-4000-8000-000000000001"));
        assertThat(data.login()).isEqualTo("dr.house");
        assertThat(data.passwordHash()).startsWith("$2a$10$");
        assertThat(data.role()).isEqualTo("ROLE_DOCTOR");
        assertThat(data.doctorId()).isEqualTo(UUID.fromString("b1000000-0000-4000-8000-000000000001"));
        assertThat(data.patientId()).isNull();
        assertThat(data.nurseId()).isNull();
        assertThat(data.createdAt()).isNotNull();
        assertThat(data.lastUpdatedAt()).isNotNull();
    }

    @Test
    void readsPatientLink() {
        assertThat(users.findByLogin("paciente.maria")).hasValueSatisfying(data -> {
            assertThat(data.role()).isEqualTo("ROLE_PATIENT");
            assertThat(data.patientId()).isEqualTo(UUID.fromString("a1000000-0000-4000-8000-000000000001"));
        });
    }

    @Test
    void unknownLoginReturnsEmpty() {
        assertThat(users.findByLogin("ghost")).isEmpty();
    }
}
