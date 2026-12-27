package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.appointment;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import br.com.fiap.hospital.scheduling.adapter.datasource.IAppointmentDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.AppointmentData;
import br.com.fiap.hospital.scheduling.domain.exception.AppointmentException;
import static br.com.fiap.hospital.scheduling.domain.exception.AppointmentException.Kind.*;

/** SQL explícito na transação do JpaTransactionManager para verificar a versão na própria escrita. */
@Repository
public class AppointmentDataSourceJpa implements IAppointmentDataSource {
    private final JdbcTemplate db;

    public AppointmentDataSourceJpa(JdbcTemplate db) {
        this.db = db;
    }

    private static Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }

    public AppointmentData find(UUID id) {
        return db.query("""
                SELECT a.*, e.doctor_id AS encounter_doctor_id, e.notes, e.recorded_at
                FROM appointment a LEFT JOIN encounter e ON e.appointment_id = a.id WHERE a.id = ?
                """, (rs, row) -> new AppointmentData(id, rs.getObject("patient_id", UUID.class),
                rs.getObject("doctor_id", UUID.class), instant(rs.getTimestamp("scheduled_at")),
                rs.getString("reason"), rs.getObject("registered_by_user_id", UUID.class),
                rs.getInt("version"), rs.getString("status"), rs.getObject("cancelled_by_user_id", UUID.class),
                instant(rs.getTimestamp("cancelled_at")), rs.getString("cancellation_reason"),
                rs.getObject("encounter_doctor_id", UUID.class), rs.getString("notes"),
                instant(rs.getTimestamp("recorded_at"))), id).stream().findFirst()
                .orElseThrow(() -> new AppointmentException(NOT_FOUND, "Consulta não encontrada."));
    }

    public UUID doctorFor(UUID user) {
        return db.query("SELECT doctor_id FROM user_account WHERE id = ? AND doctor_id IS NOT NULL",
                (rs, n) -> rs.getObject(1, UUID.class), user).stream().findFirst()
                .orElseThrow(() -> new AppointmentException(NOT_FOUND, "Cadastro médico não encontrado."));
    }

    public void save(AppointmentData a) {
        if (db.queryForList("SELECT id FROM patient WHERE id = ? FOR KEY SHARE", a.patientId()).isEmpty()) {
            throw new AppointmentException(NOT_FOUND, "Paciente não encontrado.");
        }
        if (db.queryForList("SELECT id FROM doctor WHERE id = ? FOR KEY SHARE", a.doctorId()).isEmpty()) {
            throw new AppointmentException(NOT_FOUND, "Médico não encontrado.");
        }
        try {
            if (a.version() == 1) {
                db.update("""
                        INSERT INTO appointment(id, patient_id, doctor_id, scheduled_at, reason, registered_by_user_id)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """, a.id(), a.patientId(), a.doctorId(), Timestamp.from(a.scheduledAt()),
                        a.reason(), a.registeredByUserId());
            } else {
                int changed = db.update("""
                        UPDATE appointment SET doctor_id=?, scheduled_at=?, status=?, version=?,
                            cancelled_by_user_id=?, cancelled_at=?, cancellation_reason=?, last_updated_at=now()
                        WHERE id=? AND version=?
                        """, a.doctorId(), Timestamp.from(a.scheduledAt()), a.status(), a.version(),
                        a.cancelledByUserId(), a.cancelledAt() == null ? null : Timestamp.from(a.cancelledAt()),
                        a.cancellationReason(), a.id(), a.version() - 1);
                if (changed != 1) {
                    throw new AppointmentException(STALE, "Outra edição já alterou a consulta.");
                }
            }
        } catch (DuplicateKeyException conflict) {
            if (!conflict.getMostSpecificCause().getMessage().contains("uk_appointment_schedule_doctor")) {
                throw conflict;
            }
            throw new AppointmentException(CONFLICT, "O médico já tem consulta nesse horário.");
        }
        if (a.notes() != null) {
            db.update("INSERT INTO encounter(appointment_id, doctor_id, notes, recorded_at) VALUES (?, ?, ?, ?)",
                    a.id(), a.encounterDoctorId(), a.notes(), Timestamp.from(a.recordedAt()));
        }
    }

    /** A fotografia usa o autor original mesmo quando outra pessoa altera a consulta. */
    public void register(UUID id) {
        UUID event = UUID.randomUUID();
        int rows = db.update("""
                WITH snapshot AS (
                    SELECT a.*, p.name AS patient_name, p.email, d.name AS doctor_name, d.specialty,
                           e.notes, coalesce(rd.name, n.name) AS author,
                           CASE WHEN u.doctor_id IS NULL THEN 'NURSE' ELSE 'DOCTOR' END AS role,
                           CASE WHEN a.version = 1 THEN 'APPOINTMENT_SCHEDULED'
                                WHEN a.status = 'SCHEDULED' THEN 'APPOINTMENT_RESCHEDULED'
                                ELSE 'APPOINTMENT_' || a.status END AS event_type,
                           ?::uuid AS event_id, clock_timestamp() AS occurred
                    FROM appointment a JOIN patient p ON p.id=a.patient_id JOIN doctor d ON d.id=a.doctor_id
                    JOIN user_account u ON u.id=a.registered_by_user_id
                    LEFT JOIN doctor rd ON rd.id=u.doctor_id LEFT JOIN nurse n ON n.id=u.nurse_id
                    LEFT JOIN encounter e ON e.appointment_id=a.id WHERE a.id=?
                )
                INSERT INTO published_event(id, type, appointment_id, version, occurred_at, payload)
                SELECT event_id, event_type, id, version, occurred, jsonb_build_object(
                    'eventId', event_id, 'type', event_type, 'occurredAt', occurred,
                    'appointmentId', id, 'version', version, 'patientId', patient_id,
                    'patientName', patient_name, 'patientEmail', email, 'doctorId', doctor_id,
                    'doctorName', doctor_name, 'doctorSpecialty', specialty, 'scheduledAt', scheduled_at,
                    'status', status, 'reason', reason, 'notes', notes, 'cancellationReason', cancellation_reason,
                    'registeredBy', jsonb_build_object('userId', registered_by_user_id, 'name', author, 'role', role))
                FROM snapshot
                """, event, id);
        if (rows != 1) {
            throw new IllegalStateException("Não foi possível registrar o anúncio.");
        }
        db.update("INSERT INTO event_delivery(event_id, channel) VALUES (?, 'KAFKA'), (?, 'RABBITMQ')", event, event);
    }
}
