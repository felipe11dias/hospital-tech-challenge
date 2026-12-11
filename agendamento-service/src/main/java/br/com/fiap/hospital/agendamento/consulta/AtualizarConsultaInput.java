package br.com.fiap.hospital.agendamento.consulta;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AtualizarConsultaInput(UUID medicoId, OffsetDateTime dataHora, String motivo) {}
