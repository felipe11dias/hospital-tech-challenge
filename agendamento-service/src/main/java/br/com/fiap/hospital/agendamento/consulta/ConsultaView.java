package br.com.fiap.hospital.agendamento.consulta;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ConsultaView(UUID id, Paciente paciente, Medico medico, OffsetDateTime dataHora,
        String status, String motivo, String observacoes, String motivoCancelamento,
        Autor registradoPor, int versao) {
    public record Paciente(UUID id, String nome, String email) {}
    public record Medico(UUID id, String nome, String especialidade) {}
    public record Autor(UUID usuarioId, String nome, String perfil) {}
}
