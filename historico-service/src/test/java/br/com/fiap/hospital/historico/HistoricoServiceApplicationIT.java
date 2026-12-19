package br.com.fiap.hospital.historico;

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
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.historico.support.ChavesDeTeste;
import br.com.fiap.hospital.historico.support.TokensDeTeste;

/**
 * O histórico inteiro sobe com PostgreSQL real e só a chave pública de teste: o decodificador
 * aceita o token assinado com a privada correspondente, e fora do perfil local nem o Actuator
 * fica aberto (research R10).
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class HistoricoServiceApplicationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int porta;

    @Autowired
    JwtDecoder decodificador;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        propriedades.add("spring.datasource.username", POSTGRES::getUsername);
        propriedades.add("spring.datasource.password", POSTGRES::getPassword);
        ChavesDeTeste.registrar(propriedades);
    }

    @Test
    void decodificaOTokenAssinadoComAPrivadaCorrespondente() {
        assertThat(decodificador.decode(TokensDeTeste.paciente()).getClaimAsString("pacienteId"))
                .isEqualTo(TokensDeTeste.PACIENTE_MARIA.toString());
    }

    @Test
    void actuatorExigeTokenForaDoPerfilLocal() throws Exception {
        HttpResponse<String> resposta = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/actuator/health")).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(resposta.body()).contains("\"type\":\"https://hospital.example/problemas/nao-autenticado\"");
    }

    @Test
    void graphiqlFicaDesligadoForaDoPerfilLocal() throws IOException, InterruptedException {
        HttpResponse<String> resposta = http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/graphiql"))
                        .header("Authorization", "Bearer " + TokensDeTeste.medico()).GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(resposta.statusCode()).isEqualTo(404);
    }
}
