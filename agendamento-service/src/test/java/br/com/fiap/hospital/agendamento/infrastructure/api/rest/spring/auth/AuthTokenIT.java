package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import br.com.fiap.hospital.agendamento.infrastructure.main.AgendamentoServiceApplication;
import br.com.fiap.hospital.agendamento.support.ChavesDeTeste;

/**
 * {@code POST /api/v1/auth/token} de ponta a ponta: PostgreSQL com a V1, chave de teste, e o token
 * conferido como o histórico confere, só com a chave pública (F1 CA1 a CA4; contracts/).
 */
@Testcontainers
@SpringBootTest(classes = AgendamentoServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthTokenIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final NimbusJwtDecoder VERIFICADOR = verificador();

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
    void F1_CA1_medicoRecebeTokenComPerfilUidEValidadeDeUmaHora() throws Exception {
        HttpResponse<String> resposta = pedirToken("dr.house", "Senha@Medico1");

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(resposta.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode corpo = JSON.readTree(resposta.body());
        assertThat(corpo.get("tipo").asString()).isEqualTo("Bearer");

        Jwt token = VERIFICADOR.decode(corpo.get("token").asString());
        assertThat(token.getHeaders()).containsEntry("alg", "RS256");
        assertThat(token.getSubject()).isEqualTo("dr.house");
        assertThat(token.getClaimAsString("uid")).isEqualTo("d1000000-0000-4000-8000-000000000001");
        assertThat(token.getClaimAsStringList("roles")).containsExactly("MEDICO");
        assertThat(token.getClaimAsString("iss")).isEqualTo("agendamento-service");
        assertThat(token.hasClaim("pacienteId")).isFalse();
        assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(Duration.ofHours(1));
        assertThat(Instant.parse(corpo.get("expiraEm").asString())).isEqualTo(token.getExpiresAt());
    }

    @Test
    void F1_CA2_enfermeiroRecebeTokenComPerfilEnfermeiro() throws Exception {
        HttpResponse<String> resposta = pedirToken("enf.ana", "Senha@Enfermeira1");

        assertThat(resposta.statusCode()).isEqualTo(200);
        Jwt token = VERIFICADOR.decode(JSON.readTree(resposta.body()).get("token").asString());
        assertThat(token.getSubject()).isEqualTo("enf.ana");
        assertThat(token.getClaimAsString("uid")).isEqualTo("d1000000-0000-4000-8000-000000000002");
        assertThat(token.getClaimAsStringList("roles")).containsExactly("ENFERMEIRO");
    }

    @Test
    void F1_CA3_senhaErradaRecebe401SemToken() throws Exception {
        HttpResponse<String> resposta = pedirToken("dr.house", "senha-errada");

        assertThat(resposta.statusCode()).isEqualTo(401);
        assertThat(resposta.headers().firstValue("WWW-Authenticate")).contains("Basic realm=\"agendamento\"");
        assertThat(resposta.headers().firstValue("Content-Type")).hasValueSatisfying(
                tipo -> assertThat(tipo).startsWith("application/problem+json"));
        JsonNode corpo = JSON.readTree(resposta.body());
        assertThat(corpo.get("type").asString()).isEqualTo("https://hospital.example/problemas/credenciais-invalidas");
        assertThat(corpo.get("status").asInt()).isEqualTo(401);
        assertThat(corpo.has("token")).isFalse();
    }

    @Test
    void F1_CA4_usuarioInexistenteRecebeAMesmaRespostaDaSenhaErrada() throws Exception {
        HttpResponse<String> senhaErrada = pedirToken("dr.house", "senha-errada");
        HttpResponse<String> inexistente = pedirToken("fantasma", "senha-errada");

        assertThat(inexistente.statusCode()).isEqualTo(senhaErrada.statusCode());
        assertThat(cabecalhos(inexistente)).isEqualTo(cabecalhos(senhaErrada));
        assertThat(inexistente.body()).isEqualTo(senhaErrada.body());
    }

    @Test
    void semCabecalhoBasicRecebeAMesmaResposta() throws Exception {
        HttpResponse<String> senhaErrada = pedirToken("dr.house", "senha-errada");
        HttpResponse<String> semCabecalho = http.send(
                HttpRequest.newBuilder(endereco()).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(semCabecalho.statusCode()).isEqualTo(401);
        assertThat(cabecalhos(semCabecalho)).isEqualTo(cabecalhos(senhaErrada));
        assertThat(semCabecalho.body()).isEqualTo(senhaErrada.body());
    }

    @Test
    void tokenNaoServeParaPedirOutroToken() throws Exception {
        String token = JSON.readTree(pedirToken("dr.house", "Senha@Medico1").body()).get("token").asString();

        HttpResponse<String> resposta = http.send(HttpRequest.newBuilder(endereco())
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());

        assertThat(resposta.statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> pedirToken(String login, String senha) throws IOException, InterruptedException {
        String basic = Base64.getEncoder().encodeToString((login + ":" + senha).getBytes(StandardCharsets.UTF_8));
        return http.send(HttpRequest.newBuilder(endereco())
                .header("Authorization", "Basic " + basic)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI endereco() {
        return URI.create("http://localhost:" + porta + "/api/v1/auth/token");
    }

    /** Todos os cabeçalhos, menos a data, que muda entre as duas respostas. */
    private static Map<String, List<String>> cabecalhos(HttpResponse<String> resposta) {
        Map<String, List<String>> cabecalhos = new TreeMap<>(resposta.headers().map());
        cabecalhos.remove("date");
        return cabecalhos;
    }

    private static NimbusJwtDecoder verificador() {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withPublicKey((RSAPublicKey) ChavesDeTeste.PAR.getPublic()).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer("agendamento-service"));
        return decodificador;
    }
}
