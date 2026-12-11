package br.com.fiap.hospital.agendamento;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, IdentidadeTeste.class})
@Sql(scripts = "/cadastros-teste.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
abstract class ConsultaGraphQlTestBase {
    @LocalServerPort int porta;
    @Autowired IdentidadeTeste identidade;
    @Autowired JdbcClient db;
    HttpGraphQlTester medico;
    HttpGraphQlTester enfermeiro;
    HttpGraphQlTester paciente;
    WebTestClient http;
    OffsetDateTime horario;
    static final String CAMPOS = "id versao status motivo observacoes motivoCancelamento dataHora "
            + "paciente {id nome} medico {id nome} registradoPor {usuarioId nome perfil}";
    static final String AGENDAR = "mutation($input: AgendarConsultaInput!) { agendarConsulta(input:$input) {"
            + CAMPOS + "} }";
    static final String BUSCAR = "query($id:ID!) { consulta(id:$id) {" + CAMPOS + "} }";

    @BeforeEach
    void prepararClientes() {
        http = WebTestClient.bindToServer().baseUrl("http://localhost:" + porta + "/graphql")
                .responseTimeout(java.time.Duration.ofSeconds(20)).build();
        medico = cliente("MEDICO", null);
        enfermeiro = cliente("ENFERMEIRO", null);
        paciente = cliente("PACIENTE", IdentidadeTeste.PACIENTE);
        horario = OffsetDateTime.now().plusDays(3).truncatedTo(ChronoUnit.MICROS);
    }

    HttpGraphQlTester cliente(String perfil, UUID titular) {
        return HttpGraphQlTester.builder(http.mutate()).headers(h -> h.setBearerAuth(identidade.token(perfil, titular))).build();
    }

    Map<String, Object> entrada(OffsetDateTime data, UUID pacienteId, UUID medicoId) {
        return Map.of("pacienteId", pacienteId.toString(), "medicoId", medicoId.toString(), "dataHora", data.toString());
    }

    GraphQlTester.Response agendar(HttpGraphQlTester cliente, OffsetDateTime data) {
        return cliente.document(AGENDAR).variable("input", entrada(data, IdentidadeTeste.PACIENTE, IdentidadeTeste.MEDICO)).execute();
    }

    String novaConsulta() {
        return agendar(enfermeiro, horario).path("agendarConsulta.id").entity(String.class).get();
    }

    void erro(GraphQlTester.Response resposta, String codigo) {
        resposta.errors().satisfy(erros -> {
            assertThat(erros).hasSize(1);
            assertThat(erros.getFirst().getExtensions()).containsEntry("classification", codigo);
        });
    }

    int quantidade(String tabela) {
        return db.sql("select count(*) from " + tabela).query(Integer.class).single();
    }
}
