package br.com.fiap.hospital.scheduling.domain.entity.appointment;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;
import br.com.fiap.hospital.scheduling.domain.exception.AppointmentException;
import static br.com.fiap.hospital.scheduling.domain.exception.AppointmentException.Kind.INVALID;

public record Encounter(UUID doctorId, String notes, Instant recordedAt) {
    public Encounter {
        Objects.requireNonNull(doctorId);
        Objects.requireNonNull(recordedAt);
        if (notes == null || notes.isBlank() || notes.length() > 4000) {
            throw new AppointmentException(INVALID, "Informe observações clínicas de até 4000 caracteres.");
        }
    }
}
