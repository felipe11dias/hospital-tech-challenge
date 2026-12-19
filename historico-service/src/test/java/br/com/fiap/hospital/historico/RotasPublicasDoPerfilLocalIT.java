package br.com.fiap.hospital.historico;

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

import br.com.fiap.hospital.historico.support.ChavesDeTeste;

/**
 * No perfil local, o Actuator do histórico abre sem token; o GraphQL continua fechado (research
 * R10). O GraphiQL também está liberado nesse perfil, mas só existe a partir do schema da F5.
 */
@Testcontainers
@ActiveProfiles("local")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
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

    @Test
    void actuatorAbreSemToken() throws Exception {
        HttpResponse<String> saude = get("/actuator/health");
        HttpResponse<String> banco = get("/actuator/health/db");

        // O status geral pode depender de broker que o teste não sobe; o banco, não.
        assertThat(saude.statusCode()).isNotIn(401, 403);
        assertThat(saude.body()).contains("\"db\"");
        assertThat(banco.statusCode()).isEqualTo(200);
        assertThat(banco.body()).contains("\"status\":\"UP\"");
        assertThat(get("/actuator/info").statusCode()).isEqualTo(200);
        assertThat(get("/actuator/prometheus").statusCode()).isEqualTo(200);
    }

    @Test
    void oGraphQlContinuaExigindoToken() throws Exception {
        HttpResponse<String> resposta = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/graphql"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"query\":\"{ __typename }\"}")).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(resposta.statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> get(String caminho) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
