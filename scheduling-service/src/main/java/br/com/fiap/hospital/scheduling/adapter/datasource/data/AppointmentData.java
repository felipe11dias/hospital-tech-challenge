package br.com.fiap.hospital.scheduling.adapter.datasource.data;

import java.time.Instant;
import java.util.UUID;

public record AppointmentData(UUID id, UUID patientId, UUID doctorId, Instant scheduledAt,
        String reason, UUID registeredByUserId, int version, String status,
        UUID cancelledByUserId, Instant cancelledAt, String cancellationReason,
        UUID encounterDoctorId, String notes, Instant recordedAt) {
}
