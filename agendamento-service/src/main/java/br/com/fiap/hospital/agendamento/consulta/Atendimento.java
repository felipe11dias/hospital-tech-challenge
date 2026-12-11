package br.com.fiap.hospital.agendamento.consulta;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

@Entity
public class Atendimento {
    @Id UUID consultaId;
    UUID medicoId;
    String observacoes;
    Instant registradoEm;

    protected Atendimento() {}

    Atendimento(UUID consultaId, UUID medicoId, String observacoes) {
        this.consultaId = consultaId;
        this.medicoId = medicoId;
        this.observacoes = observacoes;
        this.registradoEm = Instant.now();
    }
}
