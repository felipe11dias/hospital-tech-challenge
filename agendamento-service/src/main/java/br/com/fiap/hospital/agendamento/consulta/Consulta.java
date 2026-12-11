package br.com.fiap.hospital.agendamento.consulta;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
public class Consulta {
    @Id UUID id;
    UUID pacienteId;
    UUID medicoId;
    OffsetDateTime dataHora;
    String status;
    String motivo;
    @Version int versao = 1;
    UUID registradoPorUsuarioId;
    UUID canceladoPorUsuarioId;
    Instant canceladoEm;
    String motivoCancelamento;
    Instant createdAt;
    Instant lastUpdatedAt;

    protected Consulta() {}

    Consulta(UUID pacienteId, UUID medicoId, OffsetDateTime dataHora, String motivo, UUID autor) {
        this.id = UUID.randomUUID();
        this.pacienteId = pacienteId;
        this.medicoId = medicoId;
        this.dataHora = dataHora;
        this.motivo = motivo;
        this.registradoPorUsuarioId = autor;
        this.status = "AGENDADA";
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        this.lastUpdatedAt = createdAt;
    }

    void marcarAlteracao() {
        // Uma remarcação para o mesmo horário também precisa produzir uma nova versão.
        Instant agora = Instant.now().truncatedTo(ChronoUnit.MICROS);
        lastUpdatedAt = agora.isAfter(lastUpdatedAt) ? agora : lastUpdatedAt.plus(1, ChronoUnit.MICROS);
    }
}
