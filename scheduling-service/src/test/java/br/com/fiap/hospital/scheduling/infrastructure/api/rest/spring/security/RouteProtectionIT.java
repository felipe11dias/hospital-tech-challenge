package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.support.TestKeys;
import br.com.fiap.hospital.scheduling.support.TestTokens;

/**
 * A cadeia JWT do agendamento numa rota protegida: a de consulta, que a F2 vai ocupar. O filtro
 * responde antes de existir handler (research R12), sempre com a mesma resposta 401, que não diz
 * o motivo da recusa (contracts/jwt-claims.md; F1 CA7 a CA9).
 */
@Testcontainers
@SpringBootTest(classes = SchedulingServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RouteProtectionIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final String ROUTE = "/api/v1/appointments/e1000000-0000-4000-8000-000000000001";

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        TestKeys.register(properties);
    }

    @Test
    void F1_CA7_noTokenReceives401() throws Exception {
        assertUnauthenticated(get(null));
    }

    @Test
    void F1_CA8_expiredTokenReceives401() throws Exception {
        assertUnauthenticated(get(TestTokens.expired()));
    }

    @Test
    void F1_CA9_tamperedOrForeignKeyTokenReceives401() throws Exception {
        assertUnauthenticated(get(TestTokens.tampered()));
        assertUnauthenticated(get(TestTokens.fromAnotherKey()));
        assertUnauthenticated(get(TestTokens.fromAnotherIssuer()));
        assertUnauthenticated(get("not-a-jwt"));
    }

    @Test
    void rejectionDoesNotTellTheReason() throws Exception {
        String withoutToken = get(null).body();

        assertThat(get(TestTokens.expired()).body()).isEqualTo(withoutToken);
        assertThat(get(TestTokens.tampered()).body()).isEqualTo(withoutToken);
        assertThat(get(TestTokens.fromAnotherKey()).body()).isEqualTo(withoutToken);
    }

    @Test
    void validTokenPassesTheFilter() throws Exception {
        assertThat(get(TestTokens.patient()).statusCode()).isEqualTo(403);
        for (String token : new String[] {TestTokens.doctor(), TestTokens.nurse()}) {
            assertThat(get(token).statusCode()).isNotIn(401, 403);
        }
    }

    private static void assertUnauthenticated(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/problem+json"));
        assertThat(response.body())
                .contains("\"type\":\"https://hospital.example/problems/unauthenticated\"")
                .contains("\"status\":401");
    }

    private HttpResponse<String> get(String token) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + ROUTE)).GET();
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
