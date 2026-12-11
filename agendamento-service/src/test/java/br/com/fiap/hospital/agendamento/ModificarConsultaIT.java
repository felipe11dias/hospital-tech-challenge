package br.com.fiap.hospital.agendamento;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class ModificarConsultaIT extends ConsultaGraphQlTestBase {
    static final String ATUALIZAR = "mutation($id:ID!,$input:AtualizarConsultaInput!) { atualizarConsulta(id:$id,input:$input) {" + CAMPOS + "} }";
    static final String CANCELAR = "mutation($id:ID!) { cancelarConsulta(id:$id,motivo:\"Solicitação\") {" + CAMPOS + "} }";
    static final String ATENDER = "mutation($id:ID!,$obs:String!) { registrarAtendimento(id:$id,observacoes:$obs) {" + CAMPOS + "} }";

    GraphQlTester.Response atualizar(HttpGraphQlTester ator, String id, Map<String, ?> input) {
        return ator.document(ATUALIZAR).variable("id", id).variable("input", input).execute();
    }

    GraphQlTester.Response cancelar(HttpGraphQlTester ator, String id) {
        return ator.document(CANCELAR).variable("id", id).execute();
    }

    GraphQlTester.Response atender(HttpGraphQlTester ator, String id, String obs) {
        return ator.document(ATENDER).variable("id", id).variable("obs", obs).execute();
    }

    void conferirEventos(String id, String... tipos) {
        assertThat(db.sql("select tipo from evento_publicado where consulta_id = ? order by versao")
                .param(UUID.fromString(id)).query(String.class).list()).containsExactly(tipos);
    }

    @Test
    void F3_CA1_profissionaisRemarcamIncrementandoVersaoInclusiveNoMesmoHorario() {
        String id = novaConsulta();
        atualizar(enfermeiro, id, Map.of("dataHora", horario.plusDays(1).toString()))
                .path("atualizarConsulta.versao").entity(Integer.class).isEqualTo(2);
        atualizar(enfermeiro, id, Map.of("medicoId", IdentidadeTeste.OUTRO_MEDICO.toString()))
                .path("atualizarConsulta.medico.id").entity(String.class).isEqualTo(IdentidadeTeste.OUTRO_MEDICO.toString());
        atualizar(medico, id, Map.of("dataHora", horario.plusDays(1).toString()))
                .path("atualizarConsulta.versao").entity(Integer.class).isEqualTo(4);
        conferirEventos(id, "CONSULTA_AGENDADA", "CONSULTA_REAGENDADA", "CONSULTA_REAGENDADA", "CONSULTA_REAGENDADA");
    }

    @Test
    void F3_CA2_cancelamentoLiberaHorarioEPreservaAutoria() {
        String id = novaConsulta();
        cancelar(medico, id).path("cancelarConsulta.status").entity(String.class).isEqualTo("CANCELADA");
        assertThat(db.sql("""
                select u.login from consulta c join usuario u on u.id = c.cancelado_por_usuario_id
                where c.id = ? and c.motivo_cancelamento = 'Solicitação' and c.cancelado_em is not null
                """).param(UUID.fromString(id)).query(String.class).single()).isEqualTo("sprint2.MEDICO");
        erro(atualizar(medico, id, Map.of("motivo", "Outro")), "BAD_REQUEST");
        erro(atender(medico, id, "Exame"), "BAD_REQUEST");
        erro(cancelar(enfermeiro, id), "BAD_REQUEST");
        conferirEventos(id, "CONSULTA_AGENDADA", "CONSULTA_CANCELADA");
        String novo = novaConsulta();
        cancelar(enfermeiro, novo).path("cancelarConsulta.versao").entity(Integer.class).isEqualTo(2);
    }

    @Test
    void F3_CA3_soMedicoRegistraAtendimentoUmaVez() {
        String id = novaConsulta();
        erro(atender(enfermeiro, id, "Avaliação"), "FORBIDDEN");
        erro(atender(medico, id, "   "), "BAD_REQUEST");
        var realizada = atender(medico, id, "Avaliação");
        realizada.path("registrarAtendimento.status").entity(String.class).isEqualTo("REALIZADA");
        realizada.path("registrarAtendimento.observacoes").entity(String.class).isEqualTo("Avaliação");
        assertThat(db.sql("select medico_id from atendimento where consulta_id = ?").param(UUID.fromString(id))
                .query(UUID.class).single()).isEqualTo(IdentidadeTeste.OUTRO_MEDICO);
        erro(atender(medico, id, "Reescrita"), "BAD_REQUEST");
        erro(atualizar(enfermeiro, id, Map.of("motivo", "Outro")), "BAD_REQUEST");
        erro(cancelar(medico, id), "BAD_REQUEST");
        conferirEventos(id, "CONSULTA_AGENDADA", "CONSULTA_REALIZADA");
        assertThat(db.sql("select payload->>'observacoes' from evento_publicado where consulta_id = ? and versao = 2")
                .param(UUID.fromString(id)).query(String.class).single()).isEqualTo("Avaliação");
    }

    @Test
    void F3_CA4_edicoesSimultaneasGeramUmaAlteracaoEUmConflito(@Autowired DataSource dataSource) throws Exception {
        String id = novaConsulta();
        try (var pool = Executors.newFixedThreadPool(2); var trava = dataSource.getConnection()) {
            trava.setAutoCommit(false);
            try (var select = trava.prepareStatement("select id from consulta where id = ? for update")) {
                select.setObject(1, UUID.fromString(id));
                select.executeQuery().close();
            }
            List<Future<GraphQlTester.Response>> edicoes = new ArrayList<>();
            try {
                for (String motivo : List.of("Alteração A", "Alteração B")) {
                    Callable<GraphQlTester.Response> operacao = () -> atualizar(enfermeiro, id, Map.of("motivo", motivo));
                    edicoes.add(pool.submit(operacao));
                }
                // As duas transações já leram a mesma versão quando aguardam o UPDATE.
                await().atMost(Duration.ofSeconds(8)).until(() ->
                        db.sql("""
                                select count(*) from pg_stat_activity where datname = current_database()
                                and wait_event_type = 'Lock' and lower(query) like '%update consulta set%'
                                """).query(Integer.class).single() >= 2);
            } finally {
                trava.rollback();
            }
            var mensagens = new ArrayList<String>();
            for (var edicao : edicoes) {
                edicao.get().errors().satisfy(erros -> erros.forEach(e -> mensagens.add(e.getMessage())));
            }
            assertThat(mensagens).singleElement().asString().contains("Conflito de versão");
            conferirEventos(id, "CONSULTA_AGENDADA", "CONSULTA_REAGENDADA");
        }
    }

    @Test
    void F3_CA5_pacienteNaoModificaConsulta() {
        String id = novaConsulta();
        erro(atualizar(paciente, id, Map.of("motivo", "Troca")), "FORBIDDEN");
        erro(cancelar(paciente, id), "FORBIDDEN");
        erro(atender(paciente, id, "Avaliação"), "FORBIDDEN");
        conferirEventos(id, "CONSULTA_AGENDADA");
    }

    @Test
    void F3_CA6_remarcacoesInvalidasPreservamEstadoEVersao() {
        String id = novaConsulta();
        var ocupado = horario.plusDays(1);
        agendar(medico, ocupado).errors().verify();
        erro(atualizar(enfermeiro, id, Map.of("dataHora", ocupado.toString())), "BAD_REQUEST");
        erro(atualizar(enfermeiro, id, Map.of("dataHora", horario.minusDays(4).toString())), "BAD_REQUEST");
        erro(atualizar(medico, id, Map.of()), "BAD_REQUEST");
        erro(atualizar(medico, id, Map.of("medicoId", UUID.randomUUID().toString())), "NOT_FOUND");
        erro(cancelar(medico, UUID.randomUUID().toString()), "NOT_FOUND");
        medico.document(BUSCAR).variable("id", id).execute().path("consulta.versao").entity(Integer.class).isEqualTo(1);
        conferirEventos(id, "CONSULTA_AGENDADA");
    }
}
