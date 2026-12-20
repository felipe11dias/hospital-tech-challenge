package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.support.TestKeys;

/**
 * {@code POST /api/v1/auth/token} de ponta a ponta: PostgreSQL com a V1, chave de teste, e o token
 * conferido como o histórico confere, só com a chave pública (F1 CA1 a CA4; contracts/).
 */
@Testcontainers
@SpringBootTest(classes = SchedulingServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthTokenIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final NimbusJwtDecoder VERIFIER = verifier();

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        TestKeys.register(properties);
    }

    @Test
    void F1_CA1_doctorReceivesTokenWithRoleUidAndOneHourValidity() throws Exception {
        HttpResponse<String> response = requestToken("dr.house", "Senha@Medico1");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("type").asString()).isEqualTo("Bearer");

        Jwt token = VERIFIER.decode(body.get("token").asString());
        assertThat(token.getHeaders()).containsEntry("alg", "RS256");
        assertThat(token.getSubject()).isEqualTo("dr.house");
        assertThat(token.getClaimAsString("uid")).isEqualTo("d1000000-0000-4000-8000-000000000001");
        assertThat(token.getClaimAsStringList("roles")).containsExactly("DOCTOR");
        assertThat(token.getClaimAsString("iss")).isEqualTo("scheduling-service");
        assertThat(token.hasClaim("patientId")).isFalse();
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofHours(1));
        assertThat(Instant.parse(body.get("expiresAt").asString())).isEqualTo(token.getExpiresAt());
    }

    @Test
    void F1_CA2_nurseReceivesTokenWithNurseRole() throws Exception {
        HttpResponse<String> response = requestToken("enf.ana", "Senha@Enfermeira1");

        assertThat(response.statusCode()).isEqualTo(200);
        Jwt token = VERIFIER.decode(JSON.readTree(response.body()).get("token").asString());
        assertThat(token.getSubject()).isEqualTo("enf.ana");
        assertThat(token.getClaimAsString("uid")).isEqualTo("d1000000-0000-4000-8000-000000000002");
        assertThat(token.getClaimAsStringList("roles")).containsExactly("NURSE");
    }

    @Test
    void F1_CA3_wrongPasswordReceives401WithoutToken() throws Exception {
        HttpResponse<String> response = requestToken("dr.house", "wrong-password");

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Basic realm=\"scheduling\"");
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("type").asString()).isEqualTo("https://hospital.example/problems/invalid-credentials");
        assertThat(body.get("status").asInt()).isEqualTo(401);
        assertThat(body.has("token")).isFalse();
    }

    @Test
    void F1_CA4_unknownUserReceivesSameResponseAsWrongPassword() throws Exception {
        HttpResponse<String> wrongPassword = requestToken("dr.house", "wrong-password");
        HttpResponse<String> nonexistent = requestToken("ghost", "wrong-password");

        assertThat(nonexistent.statusCode()).isEqualTo(wrongPassword.statusCode());
        assertThat(headers(nonexistent)).isEqualTo(headers(wrongPassword));
        assertThat(nonexistent.body()).isEqualTo(wrongPassword.body());
    }

    @Test
    void F1_CA5_patientReceivesTokenWithPatientId() throws Exception {
        HttpResponse<String> response = requestToken("paciente.maria", "Senha@Paciente1");

        assertThat(response.statusCode()).isEqualTo(200);
        Jwt token = VERIFIER.decode(JSON.readTree(response.body()).get("token").asString());
        assertThat(token.getSubject()).isEqualTo("paciente.maria");
        assertThat(token.getClaimAsStringList("roles")).containsExactly("PATIENT");
        assertThat(token.getClaimAsString("patientId")).isEqualTo("a1000000-0000-4000-8000-000000000001");
    }

    @Test
    void F1_CA6_doctorReceivesTokenWithoutPatientId() throws Exception {
        for (String[] professional : new String[][] {{"dr.house", "Senha@Medico1"}, {"enf.ana", "Senha@Enfermeira1"}}) {
            HttpResponse<String> response = requestToken(professional[0], professional[1]);

            Jwt token = VERIFIER.decode(JSON.readTree(response.body()).get("token").asString());
            assertThat(token.hasClaim("patientId")).as(professional[0]).isFalse();
        }
    }

    @Test
    void patientWithoutPatientRecordReceives500InconsistentData() throws Exception {
        // PATIENT vinculado a um médico: o banco aceita (um vínculo só), a regra do domínio não.
        jdbc.update("""
                INSERT INTO doctor (id, name, crm, specialty, created_at, last_updated_at, created_by, last_updated_by)
                VALUES ('b1000000-0000-4000-8000-000000000099', 'Medico Avulso', 'CRM-SP 999999', 'Clínica médica',
                        now(), now(), 'teste', 'teste')""");
        jdbc.update("""
                INSERT INTO user_account (id, login, password_hash, doctor_id, created_at, last_updated_at, created_by, last_updated_by)
                SELECT 'd1000000-0000-4000-8000-000000000099', 'patient.without.record', password_hash,
                       'b1000000-0000-4000-8000-000000000099', now(), now(), 'teste', 'teste'
                  FROM user_account WHERE login = 'dr.house'""");
        jdbc.update("""
                INSERT INTO user_role (user_id, role_id)
                SELECT 'd1000000-0000-4000-8000-000000000099', id FROM role WHERE name = 'ROLE_PATIENT'""");

        HttpResponse<String> response = requestToken("patient.without.record", "Senha@Medico1");

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.get("type").asString()).isEqualTo("https://hospital.example/problems/inconsistent-data");
        assertThat(body.has("token")).isFalse();
        assertThat(response.body()).doesNotContain("d1000000-0000-4000-8000-000000000099").doesNotContain("Exception");
    }

    @Test
    void noBasicHeaderReceivesSameResponse() throws Exception {
        HttpResponse<String> wrongPassword = requestToken("dr.house", "wrong-password");
        HttpResponse<String> withoutHeader = http.send(
                HttpRequest.newBuilder(address()).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(withoutHeader.statusCode()).isEqualTo(401);
        assertThat(headers(withoutHeader)).isEqualTo(headers(wrongPassword));
        assertThat(withoutHeader.body()).isEqualTo(wrongPassword.body());
    }

    @Test
    void tokenCannotBeUsedToRequestAnotherToken() throws Exception {
        String token = JSON.readTree(requestToken("dr.house", "Senha@Medico1").body()).get("token").asString();

        HttpResponse<String> response = http.send(HttpRequest.newBuilder(address())
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void otherMethodOnTokenRouteReceives405WithAllowPost() throws Exception {
        String basic = Base64.getEncoder().encodeToString("dr.house:Senha@Medico1".getBytes(StandardCharsets.UTF_8));
        HttpResponse<String> withCredentials = http.send(HttpRequest.newBuilder(address())
                .header("Authorization", "Basic " + basic).GET().build(), HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> withoutCredentials = http.send(HttpRequest.newBuilder(address()).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        for (HttpResponse<String> response : List.of(withCredentials, withoutCredentials)) {
            assertThat(response.statusCode()).isEqualTo(405);
            assertThat(response.headers().firstValue("Allow")).contains("POST");
            assertThat(response.body())
                    .contains("\"type\":\"https://hospital.example/problems/method-not-allowed\"")
                    .doesNotContain("token");
        }
    }

    private HttpResponse<String> requestToken(String login, String password) throws IOException, InterruptedException {
        String basic = Base64.getEncoder().encodeToString((login + ":" + password).getBytes(StandardCharsets.UTF_8));
        return http.send(HttpRequest.newBuilder(address())
                .header("Authorization", "Basic " + basic)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI address() {
        return URI.create("http://localhost:" + port + "/api/v1/auth/token");
    }

    /** Todos os cabeçalhos, menos a data, que muda entre as duas respostas. */
    private static Map<String, List<String>> headers(HttpResponse<String> response) {
        Map<String, List<String>> headers = new TreeMap<>(response.headers().map());
        headers.remove("date");
        return headers;
    }

    private static NimbusJwtDecoder verifier() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) TestKeys.KEY_PAIR.getPublic()).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("scheduling-service"));
        return decoder;
    }
}
