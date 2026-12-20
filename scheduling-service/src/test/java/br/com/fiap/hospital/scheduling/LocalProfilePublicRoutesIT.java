package br.com.fiap.hospital.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.support.TestKeys;

/**
 * No perfil local, o do docker compose, o Actuator e a documentação interativa abrem sem token;
 * a API continua fechada (research R10). Fora dele, {@link SchedulingServiceApplicationIT} prova
 * que nem o Actuator abre.
 */
@Testcontainers
@ActiveProfiles("local")
@SpringBootTest(classes = SchedulingServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LocalProfilePublicRoutesIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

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

    /**
     * O status geral depende dos brokers, que este teste não sobe (no CI, o RabbitMQ não existe e o
     * health sai 503). Por isso a prova é que o health abre sem token e que o banco está UP.
     */
    @Test
    void healthOpensWithoutTokenWithComponents() throws Exception {
        HttpResponse<String> overall = get("/actuator/health");
        HttpResponse<String> database = get("/actuator/health/db");

        assertThat(overall.statusCode()).isNotIn(401, 403);
        assertThat(overall.body()).contains("\"components\"").contains("\"db\"");
        assertThat(database.statusCode()).isEqualTo(200);
        assertThat(database.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void infoAndPrometheusOpenWithoutToken() throws Exception {
        assertThat(get("/actuator/info").statusCode()).isEqualTo(200);
        HttpResponse<String> metrics = get("/actuator/prometheus");
        assertThat(metrics.statusCode()).isEqualTo(200);
        assertThat(metrics.body()).contains("jvm_memory_used_bytes");
    }

    @Test
    void apiDocsOpenWithoutTokenWithBothSchemes() throws Exception {
        HttpResponse<String> openApi = get("/v3/api-docs");

        assertThat(openApi.statusCode()).isEqualTo(200);
        assertThat(openApi.body()).contains("/api/v1/auth/token").contains("\"basic\"").contains("\"bearer\"");
        assertThat(get("/swagger-ui/index.html").statusCode()).isEqualTo(200);
    }

    @Test
    void apiStillRequiresToken() throws Exception {
        assertThat(get("/api/v1/appointments").statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
