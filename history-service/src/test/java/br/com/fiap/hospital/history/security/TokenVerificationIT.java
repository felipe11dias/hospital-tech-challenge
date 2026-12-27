package br.com.fiap.hospital.history.security;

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

import br.com.fiap.hospital.history.support.TestKeys;
import br.com.fiap.hospital.history.support.TestTokens;

/**
 * A verificação do token no histórico, em {@code POST /graphql}, a rota que a F5 vai ocupar. Sem
 * schema ainda, o Spring for GraphQL não a registra: o filtro decide antes, e o token válido passa
 * dele (hoje, 404). O histórico não tem cadastro de usuários (F1 FR-011; CA7 a CA10; research R12).
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TokenVerificationIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final String QUERY = "{\"query\":\"{ __typename }\"}";

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    int port;

    @Autowired
    ApplicationContext context;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        TestKeys.register(properties);
    }

    @Test
    void F1_CA7_noTokenReceives401() throws Exception {
        assertUnauthenticated(graphql(null));
    }

    @Test
    void F1_CA8_expiredTokenReceives401() throws Exception {
        assertUnauthenticated(graphql(TestTokens.expired()));
    }

    @Test
    void F1_CA9_tamperedOrForeignKeyTokenReceives401() throws Exception {
        assertUnauthenticated(graphql(TestTokens.tampered()));
        assertUnauthenticated(graphql(TestTokens.fromAnotherKey()));
        assertUnauthenticated(graphql(TestTokens.fromAnotherIssuer()));
    }

    @Test
    void F1_CA10_historyAcceptsValidTokenWithoutUserRegistry() throws Exception {
        for (String token : new String[] {TestTokens.doctor(), TestTokens.nurse(), TestTokens.patient()}) {
            assertThat(graphql(token).statusCode()).isNotIn(401, 403);
        }
        assertThat(context.getBeanNamesForType(UserDetailsService.class)).isEmpty();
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

    private HttpResponse<String> graphql(String token) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/graphql"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(QUERY));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
