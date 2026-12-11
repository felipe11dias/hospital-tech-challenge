package br.com.fiap.hospital.agendamento.evento;

import br.com.fiap.hospital.agendamento.consulta.ConsultaView;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

record ConsultaEvent(UUID eventId, TipoEvento tipo, Instant ocorridoEm, UUID consultaId, int versao,
        UUID pacienteId, String pacienteNome, String pacienteEmail, UUID medicoId, String medicoNome,
        String medicoEspecialidade, OffsetDateTime dataHora, String status, String motivo,
        String observacoes, String motivoCancelamento, ConsultaView.Autor registradoPor) {

    static ConsultaEvent de(TipoEvento tipo, ConsultaView c) {
        return new ConsultaEvent(UUID.randomUUID(), tipo, Instant.now(), c.id(), c.versao(),
                c.paciente().id(), c.paciente().nome(), c.paciente().email(), c.medico().id(),
                c.medico().nome(), c.medico().especialidade(), c.dataHora(), c.status(), c.motivo(),
                c.observacoes(), c.motivoCancelamento(), c.registradoPor());
    }
}
