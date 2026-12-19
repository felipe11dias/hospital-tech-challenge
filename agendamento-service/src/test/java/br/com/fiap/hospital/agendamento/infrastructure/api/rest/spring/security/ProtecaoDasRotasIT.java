package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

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

import br.com.fiap.hospital.agendamento.infrastructure.main.AgendamentoServiceApplication;
import br.com.fiap.hospital.agendamento.support.ChavesDeTeste;
import br.com.fiap.hospital.agendamento.support.TokensDeTeste;

/**
 * A cadeia JWT do agendamento numa rota protegida: a de consulta, que a F2 vai ocupar. O filtro
 * responde antes de existir handler (research R12), sempre com a mesma resposta 401, que não diz
 * o motivo da recusa (contracts/jwt-claims.md; F1 CA7 a CA9).
 */
@Testcontainers
@SpringBootTest(classes = AgendamentoServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProtecaoDasRotasIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final String ROTA = "/api/v1/consultas/e1000000-0000-4000-8000-000000000001";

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
    void F1_CA7_semTokenRecebe401() throws Exception {
        assertNaoAutenticado(get(null));
    }

    @Test
    void F1_CA8_tokenExpiradoRecebe401() throws Exception {
        assertNaoAutenticado(get(TokensDeTeste.expirado()));
    }

    @Test
    void F1_CA9_tokenAdulteradoOuDeOutraChaveRecebe401() throws Exception {
        assertNaoAutenticado(get(TokensDeTeste.adulterado()));
        assertNaoAutenticado(get(TokensDeTeste.deOutraChave()));
        assertNaoAutenticado(get(TokensDeTeste.deOutroEmissor()));
        assertNaoAutenticado(get("nao-e-um-jwt"));
    }

    @Test
    void aRecusaNaoDizOMotivo() throws Exception {
        String semToken = get(null).body();

        assertThat(get(TokensDeTeste.expirado()).body()).isEqualTo(semToken);
        assertThat(get(TokensDeTeste.adulterado()).body()).isEqualTo(semToken);
        assertThat(get(TokensDeTeste.deOutraChave()).body()).isEqualTo(semToken);
    }

    @Test
    void tokenValidoPassaDoFiltro() throws Exception {
        for (String token : new String[] {TokensDeTeste.medico(), TokensDeTeste.enfermeiro(), TokensDeTeste.paciente()}) {
            assertThat(get(token).statusCode()).isNotIn(401, 403);
        }
    }

    private static void assertNaoAutenticado(HttpResponse<String> resposta) {
        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(resposta.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        assertThat(resposta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith("application/problem+json"));
        assertThat(resposta.body())
                .contains("\"type\":\"https://hospital.example/problemas/nao-autenticado\"")
                .contains("\"status\":401");
    }

    private HttpResponse<String> get(String token) throws IOException, InterruptedException {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + ROTA)).GET();
        if (token != null) {
            requisicao.header("Authorization", "Bearer " + token);
        }
        return http.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
    }
}
