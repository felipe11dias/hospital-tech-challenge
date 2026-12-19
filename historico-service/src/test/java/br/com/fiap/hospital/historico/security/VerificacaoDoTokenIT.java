package br.com.fiap.hospital.historico.security;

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
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.historico.support.ChavesDeTeste;
import br.com.fiap.hospital.historico.support.TokensDeTeste;

/**
 * A verificação do token no histórico, em {@code POST /graphql}, a rota que a F5 vai ocupar. Sem
 * schema ainda, o Spring for GraphQL não a registra: o filtro decide antes, e o token válido passa
 * dele (hoje, 404). O histórico não tem cadastro de usuários (F1 FR-011; CA7 a CA10; research R12).
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VerificacaoDoTokenIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final String CONSULTA = "{\"query\":\"{ __typename }\"}";

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int porta;

    @Autowired
    ApplicationContext contexto;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        propriedades.add("spring.datasource.username", POSTGRES::getUsername);
        propriedades.add("spring.datasource.password", POSTGRES::getPassword);
        ChavesDeTeste.registrar(propriedades);
    }

    @Test
    void F1_CA7_semTokenRecebe401() throws Exception {
        assertNaoAutenticado(graphql(null));
    }

    @Test
    void F1_CA8_tokenExpiradoRecebe401() throws Exception {
        assertNaoAutenticado(graphql(TokensDeTeste.expirado()));
    }

    @Test
    void F1_CA9_tokenAdulteradoOuDeOutraChaveRecebe401() throws Exception {
        assertNaoAutenticado(graphql(TokensDeTeste.adulterado()));
        assertNaoAutenticado(graphql(TokensDeTeste.deOutraChave()));
        assertNaoAutenticado(graphql(TokensDeTeste.deOutroEmissor()));
    }

    @Test
    void F1_CA10_historicoAceitaTokenValidoSemCadastroDeUsuarios() throws Exception {
        for (String token : new String[] {TokensDeTeste.medico(), TokensDeTeste.enfermeiro(), TokensDeTeste.paciente()}) {
            assertThat(graphql(token).statusCode()).isNotIn(401, 403);
        }
        assertThat(contexto.getBeanNamesForType(UserDetailsService.class)).isEmpty();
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

    private HttpResponse<String> graphql(String token) throws IOException, InterruptedException {
        HttpRequest.Builder requisicao = HttpRequest.newBuilder(URI.create("http://localhost:" + porta + "/graphql"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(CONSULTA));
        if (token != null) {
            requisicao.header("Authorization", "Bearer " + token);
        }
        return http.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
    }
}
