package br.com.fiap.hospital.agendamento.consulta;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AgendarConsultaInput(UUID pacienteId, UUID medicoId, OffsetDateTime dataHora, String motivo) {}
