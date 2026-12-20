package br.com.fiap.hospital.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.support.TestKeys;
import br.com.fiap.hospital.scheduling.support.TestTokens;

/**
 * O agendamento inteiro sobe com PostgreSQL real e a chave de teste: a V1 é aplicada, o
 * decodificador aceita o token da chave do serviço e a cadeia JWT responde em ProblemDetail.
 * Sem o perfil local, nem o Actuator fica aberto (research R10).
 */
@Testcontainers
@SpringBootTest(classes = SchedulingServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SchedulingServiceApplicationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JwtDecoder decoder;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        TestKeys.register(properties);
    }

    @Test
    void appliesIdentityMigration() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_account", Integer.class)).isEqualTo(3);
    }

    @Test
    void decodesTokenSignedWithServiceKey() {
        assertThat(decoder.decode(TestTokens.doctor()).getSubject()).isEqualTo("dr.house");
    }

    @Test
    void rejectsRequestWithoutTokenWithProblemDetail() throws Exception {
        HttpResponse<String> response = get("/api/v1/appointments", null);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(response.body())
                .contains("\"type\":\"https://hospital.example/problems/unauthenticated\"")
                .contains("\"status\":401")
                .doesNotContain("Exception");
    }

    @Test
    void actuatorRequiresTokenOutsideLocalProfile() throws Exception {
        assertThat(get("/actuator/health", null).statusCode()).isEqualTo(401);
    }

    @Test
    void acceptsValidTokenAndAnswersUnknownRouteWithProblemDetail() throws Exception {
        HttpResponse<String> response = get("/api/v1/does-not-exist", TestTokens.doctor());

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(response.body())
                .contains("\"type\":\"https://hospital.example/problems/not-found\"")
                .contains("\"status\":404")
                .doesNotContain("static resource");
    }

    private HttpResponse<String> get(String path, String token) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
