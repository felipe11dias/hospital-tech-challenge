package br.com.fiap.hospital.agendamento;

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

import br.com.fiap.hospital.agendamento.infrastructure.main.AgendamentoServiceApplication;
import br.com.fiap.hospital.agendamento.support.ChavesDeTeste;

/**
 * No perfil local, o do docker compose, o Actuator e a documentação interativa abrem sem token;
 * a API continua fechada (research R10). Fora dele, {@link AgendamentoServiceApplicationIT} prova
 * que nem o Actuator abre.
 */
@Testcontainers
@ActiveProfiles("local")
@SpringBootTest(classes = AgendamentoServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RotasPublicasDoPerfilLocalIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int porta;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        propriedades.add("spring.datasource.username", POSTGRES::getUsername);
        propriedades.add("spring.datasource.password", POSTGRES::getPassword);
        ChavesDeTeste.registrar(propriedades);
    }

    /**
     * O status geral depende dos brokers, que este teste não sobe (no CI, o RabbitMQ não existe e o
     * health sai 503). Por isso a prova é que o health abre sem token e que o banco está UP.
     */
    @Test
    void healthAbreSemTokenComOsComponentes() throws Exception {
        HttpResponse<String> geral = get("/actuator/health");
        HttpResponse<String> banco = get("/actuator/health/db");

        assertThat(geral.statusCode()).isNotIn(401, 403);
        assertThat(geral.body()).contains("\"components\"").contains("\"db\"");
        assertThat(banco.statusCode()).isEqualTo(200);
        assertThat(banco.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void infoEPrometheusAbremSemToken() throws Exception {
        assertThat(get("/actuator/info").statusCode()).isEqualTo(200);
        HttpResponse<String> metricas = get("/actuator/prometheus");
        assertThat(metricas.statusCode()).isEqualTo(200);
        assertThat(metricas.body()).contains("jvm_memory_used_bytes");
    }

    @Test
    void documentacaoDaApiAbreSemTokenComOsDoisEsquemas() throws Exception {
        HttpResponse<String> openApi = get("/v3/api-docs");

        assertThat(openApi.statusCode()).isEqualTo(200);
        assertThat(openApi.body()).contains("/api/v1/auth/token").contains("\"basic\"").contains("\"bearer\"");
        assertThat(get("/swagger-ui/index.html").statusCode()).isEqualTo(200);
    }

    @Test
    void aApiContinuaExigindoToken() throws Exception {
        assertThat(get("/api/v1/consultas").statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> get(String caminho) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
