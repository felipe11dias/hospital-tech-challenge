package br.com.fiap.hospital.scheduling.adapter.presenter.view;

import java.time.Instant;
import java.util.UUID;

public record AppointmentView(UUID id, UUID patientId, UUID doctorId, Instant scheduledAt,
        String reason, UUID registeredByUserId, int version, String status,
        UUID cancelledByUserId, Instant cancelledAt, String cancellationReason,
        UUID encounterDoctorId, String notes, Instant recordedAt) {
}
