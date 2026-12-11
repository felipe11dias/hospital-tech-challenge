package br.com.fiap.hospital.agendamento;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

class AgendarConsultaIT extends ConsultaGraphQlTestBase {
    @Test
    void F2_CA1_enfermeiroAgendaEConsultaRetratoCompleto() {
        var input = new HashMap<>(entrada(horario, IdentidadeTeste.PACIENTE, IdentidadeTeste.MEDICO));
        input.put("motivo", "Retorno");
        var resultado = enfermeiro.document(AGENDAR).variable("input", input).execute();
        String id = resultado.path("agendarConsulta.id").entity(String.class).get();
        var leitura = enfermeiro.document(BUSCAR).variable("id", id).execute();
        leitura.path("consulta.status").entity(String.class).isEqualTo("AGENDADA");
        leitura.path("consulta.versao").entity(Integer.class).isEqualTo(1);
        leitura.path("consulta.registradoPor.perfil").entity(String.class).isEqualTo("ENFERMEIRO");
        leitura.path("consulta.paciente.nome").entity(String.class).isEqualTo("Paciente de teste");
        leitura.path("consulta.medico.id").entity(String.class).isEqualTo(IdentidadeTeste.MEDICO.toString());
        leitura.path("consulta.motivo").entity(String.class).isEqualTo("Retorno");
        assertThat(db.sql("""
                select count(*) from evento_publicado where consulta_id = ? and versao = 1
                and tipo = 'CONSULTA_AGENDADA' and payload->>'eventId' = id::text
                and payload->>'pacienteEmail' = 'sprint2@example.invalid'
                and payload->'registradoPor'->>'nome' = 'Enfermeira da recepção'
                """).param(UUID.fromString(id)).query(Integer.class).single()).isOne();
        paciente.document(BUSCAR).variable("id", id).execute().path("consulta.id").entity(String.class).isEqualTo(id);
        erro(cliente("PACIENTE", UUID.randomUUID()).document(BUSCAR).variable("id", id).execute(), "FORBIDDEN");
        erro(cliente("PACIENTE", null).document(BUSCAR).variable("id", id).execute(), "FORBIDDEN");
    }

    @Test
    void F2_CA2_dataPassadaNaoGravaNemAnuncia() {
        int antes = quantidade("consulta"), eventos = quantidade("evento_publicado");
        var resposta = agendar(enfermeiro, OffsetDateTime.now().minusHours(1));
        erro(resposta, "BAD_REQUEST");
        resposta.errors().satisfy(e -> assertThat(e.getFirst().getMessage()).isEqualTo("dataHora deve ser futura"));
        assertThat(quantidade("consulta")).isEqualTo(antes);
        assertThat(quantidade("evento_publicado")).isEqualTo(eventos);
    }

    @Test
    void F2_CA3_conflitoDeHorarioPreservaAgenda() {
        agendar(medico, horario).path("agendarConsulta.registradoPor.perfil").entity(String.class).isEqualTo("MEDICO");
        int consultas = quantidade("consulta"), eventos = quantidade("evento_publicado");
        erro(agendar(enfermeiro, horario), "BAD_REQUEST");
        assertThat(quantidade("consulta")).isEqualTo(consultas);
        assertThat(quantidade("evento_publicado")).isEqualTo(eventos);
        enfermeiro.document(AGENDAR).variable("input", entrada(horario, IdentidadeTeste.PACIENTE, IdentidadeTeste.OUTRO_MEDICO))
                .execute().path("agendarConsulta.status").entity(String.class).isEqualTo("AGENDADA");
    }

    @Test
    void F2_CA4_pacienteESemCredencialNaoAgendam() {
        int consultas = quantidade("consulta"), eventos = quantidade("evento_publicado");
        erro(agendar(paciente, horario), "FORBIDDEN");
        http.post().contentType(MediaType.APPLICATION_JSON).bodyValue(Map.of("query", AGENDAR))
                .exchange().expectStatus().isUnauthorized();
        assertThat(quantidade("consulta")).isEqualTo(consultas);
        assertThat(quantidade("evento_publicado")).isEqualTo(eventos);
    }

    @Test
    void F2_CA5_cadastrosAusentesEMotivoLongoNaoGeramEfeitos() {
        int consultas = quantidade("consulta"), eventos = quantidade("evento_publicado");
        erro(enfermeiro.document(AGENDAR).variable("input", entrada(horario, UUID.randomUUID(), IdentidadeTeste.MEDICO))
                .execute(), "NOT_FOUND");
        erro(enfermeiro.document(AGENDAR).variable("input", entrada(horario, IdentidadeTeste.PACIENTE, UUID.randomUUID()))
                .execute(), "NOT_FOUND");
        var input = new HashMap<>(entrada(horario, IdentidadeTeste.PACIENTE, IdentidadeTeste.MEDICO));
        input.put("motivo", "x".repeat(501));
        erro(enfermeiro.document(AGENDAR).variable("input", input).execute(), "BAD_REQUEST");
        erro(medico.document(BUSCAR).variable("id", UUID.randomUUID().toString()).execute(), "NOT_FOUND");
        assertThat(quantidade("consulta")).isEqualTo(consultas);
        assertThat(quantidade("evento_publicado")).isEqualTo(eventos);
    }
}
