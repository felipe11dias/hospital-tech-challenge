package br.com.fiap.hospital.agendamento;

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

import br.com.fiap.hospital.agendamento.infrastructure.main.AgendamentoServiceApplication;
import br.com.fiap.hospital.agendamento.support.ChavesDeTeste;
import br.com.fiap.hospital.agendamento.support.TokensDeTeste;

/**
 * O agendamento inteiro sobe com PostgreSQL real e a chave de teste: a V1 é aplicada, o
 * decodificador aceita o token da chave do serviço e a cadeia JWT responde em ProblemDetail.
 * Sem o perfil local, nem o Actuator fica aberto (research R10).
 */
@Testcontainers
@SpringBootTest(classes = AgendamentoServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AgendamentoServiceApplicationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int porta;

    @Autowired
    JdbcTemplate jdbc;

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
    void aplicaAMigracaoDeIdentidade() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM usuario", Integer.class)).isEqualTo(3);
    }

    @Test
    void decodificaOTokenAssinadoComAChaveDoServico() {
        assertThat(decodificador.decode(TokensDeTeste.medico()).getSubject()).isEqualTo("dr.house");
    }

    @Test
    void recusaRequisicaoSemTokenComProblemDetail() throws Exception {
        HttpResponse<String> resposta = get("/api/v1/consultas", null);

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(resposta.headers().firstValue("WWW-Authenticate")).contains("Bearer");
        assertThat(resposta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith("application/problem+json"));
        assertThat(resposta.body())
                .contains("\"type\":\"https://hospital.example/problemas/nao-autenticado\"")
                .contains("\"status\":401")
                .doesNotContain("Exception");
    }

    @Test
    void actuatorExigeTokenForaDoPerfilLocal() throws Exception {
        assertThat(get("/actuator/health", null).statusCode()).isEqualTo(401);
    }

    @Test
    void aceitaTokenValidoERespondeRotaInexistenteComProblemDetail() throws Exception {
        HttpResponse<String> resposta = get("/api/v1/nao-existe", TokensDeTeste.medico());

        assertThat(resposta.statusCode()).isEqualTo(404);
        assertThat(resposta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith("application/problem+json"));
        assertThat(resposta.body())
                .contains("\"type\":\"https://hospital.example/problemas/nao-encontrado\"")
                .contains("\"status\":404")
                .doesNotContain("static resource");
    }

    private HttpResponse<String> get(String caminho, String token) throws IOException, InterruptedException {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho)).GET();
        if (token != null) {
            requisicao.header("Authorization", "Bearer " + token);
        }
        return http.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
    }
}
