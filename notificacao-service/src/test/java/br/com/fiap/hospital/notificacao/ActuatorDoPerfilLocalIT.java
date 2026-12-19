package br.com.fiap.hospital.notificacao;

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
import org.testcontainers.mongodb.MongoDBContainer;

/**
 * As notificações não têm API de negócio: no perfil local expõem só o Actuator, que o compose e a
 * collection do Postman usam para saber se o serviço está de pé.
 */
@Testcontainers
@ActiveProfiles("local")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ActuatorDoPerfilLocalIT {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int porta;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.mongodb.uri", () -> MONGO.getReplicaSetUrl("notificacao"));
    }

    @Test
    void healthMostraOMongoDbDePe() throws Exception {
        HttpResponse<String> saude = get("/actuator/health");

        assertThat(saude.body()).contains("\"mongo\":{").contains("\"livenessState\":{\"status\":\"UP\"}");
        assertThat(get("/actuator/health/liveness").statusCode()).isEqualTo(200);
    }

    @Test
    void infoEPrometheusRespondem() throws Exception {
        assertThat(get("/actuator/info").statusCode()).isEqualTo(200);
        assertThat(get("/actuator/prometheus").body()).contains("jvm_memory_used_bytes");
    }

    private HttpResponse<String> get(String caminho) throws IOException, InterruptedException {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
