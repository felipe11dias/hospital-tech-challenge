package br.com.fiap.hospital.scheduling.domain.entity.appointment;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import br.com.fiap.hospital.scheduling.domain.exception.AppointmentException;
import static br.com.fiap.hospital.scheduling.domain.exception.AppointmentException.Kind.*;
import static br.com.fiap.hospital.scheduling.domain.entity.appointment.AppointmentStatus.*;

/** Cada mudança produz uma nova versão inteira do agregado, inclusive ao manter o horário. */
public record Appointment(UUID id, UUID patientId, UUID doctorId, Instant scheduledAt,
        String reason, UUID registeredByUserId, int version, AppointmentStatus status,
        UUID cancelledByUserId, Instant cancelledAt, String cancellationReason, Encounter encounter) {

    public Appointment {
        Objects.requireNonNull(id);
        Objects.requireNonNull(patientId);
        Objects.requireNonNull(doctorId);
        Objects.requireNonNull(scheduledAt);
        Objects.requireNonNull(registeredByUserId);
        Objects.requireNonNull(status);
        if (version < 1 || (status == COMPLETED) != (encounter != null)
                || (status == CANCELLED) != (cancelledAt != null)
                || (status == CANCELLED) != (cancelledByUserId != null)
                || (status != CANCELLED && cancellationReason != null)) {
            throw new AppointmentException(INVALID, "Estado de consulta inconsistente.");
        }
        if ((reason != null && reason.length() > 500)
                || (cancellationReason != null && cancellationReason.length() > 500)) {
            throw new AppointmentException(INVALID, "O motivo deve ter até 500 caracteres.");
        }
    }

    private static Instant future(Instant time, Instant now) {
        if (time == null || !time.truncatedTo(ChronoUnit.MICROS).isAfter(now)) {
            throw new AppointmentException(INVALID, "A data da consulta deve ser futura.");
        }
        return time.truncatedTo(ChronoUnit.MICROS);
    }

    public static Appointment schedule(UUID patient, UUID doctor, Instant time, String reason,
                                       UUID author, Instant now) {
        if (patient == null || doctor == null) {
            throw new AppointmentException(INVALID, "Informe paciente e médico.");
        }
        return new Appointment(UUID.randomUUID(), patient, doctor, future(time, now), reason,
                author, 1, SCHEDULED, null, null, null, null);
    }

    private void checkChange(int expected) {
        if (expected != version) {
            throw new AppointmentException(STALE, "A consulta mudou. Leia novamente antes de editar.");
        }
        if (status != SCHEDULED) {
            throw new AppointmentException(TRANSITION, "Somente uma consulta agendada pode ser alterada.");
        }
    }

    public Appointment reschedule(int expected, UUID doctor, Instant time, Instant now) {
        checkChange(expected);
        if (doctor == null && time == null) {
            throw new AppointmentException(INVALID, "Informe novo horário ou médico.");
        }
        return new Appointment(id, patientId, doctor == null ? doctorId : doctor,
                future(time == null ? scheduledAt : time, now), reason, registeredByUserId,
                version + 1, SCHEDULED, null, null, null, null);
    }

    public Appointment cancel(int expected, UUID author, String explanation, Instant now) {
        checkChange(expected);
        return new Appointment(id, patientId, doctorId, scheduledAt, reason, registeredByUserId,
                version + 1, CANCELLED, author, now, explanation, null);
    }

    public Appointment complete(int expected, UUID doctor, String notes, Instant now) {
        checkChange(expected);
        return new Appointment(id, patientId, doctorId, scheduledAt, reason, registeredByUserId,
                version + 1, COMPLETED, null, null, null, new Encounter(doctor, notes, now));
    }
}
