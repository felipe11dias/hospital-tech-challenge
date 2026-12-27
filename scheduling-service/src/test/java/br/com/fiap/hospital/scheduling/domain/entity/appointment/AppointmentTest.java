package br.com.fiap.hospital.scheduling.domain.entity.appointment;

import static org.assertj.core.api.Assertions.*;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import br.com.fiap.hospital.scheduling.domain.exception.AppointmentException;

class AppointmentTest {
    private final UUID patient = UUID.randomUUID();
    private final UUID doctor = UUID.randomUUID();
    private final UUID author = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-12-01T12:00:00Z");
    private final Instant slot = now.plusSeconds(60);
    private final Appointment initial = Appointment.schedule(patient, doctor, slot, null, author, now);

    @Test void strictlyFutureEvenWhenOnlyDoctorChanges() {
        assertThatThrownBy(() -> Appointment.schedule(patient, doctor, now, null, author, now))
                .isInstanceOf(AppointmentException.class);
        assertThatThrownBy(() -> initial.reschedule(1, UUID.randomUUID(), null, slot))
                .isInstanceOf(AppointmentException.class);
    }

    @Test void sameSlotStillIncrementsVersion() {
        assertThat(initial.reschedule(1, null, slot, now).version()).isEqualTo(2);
        assertThatThrownBy(() -> initial.reschedule(1, null, null, now)).isInstanceOf(AppointmentException.class);
    }

    @Test void limitsAndRequiredNotes() {
        assertThat(initial.complete(1, doctor, "x".repeat(4000), now).encounter().doctorId()).isEqualTo(doctor);
        for (String notes : new String[]{"  ", "x".repeat(4001)}) {
            assertThatThrownBy(() -> initial.complete(1, doctor, notes, now)).isInstanceOf(AppointmentException.class);
        }
        assertThatThrownBy(() -> initial.cancel(1, author, "x".repeat(501), now))
                .isInstanceOf(AppointmentException.class);
    }

    @Test void bothFinalStatesRejectAllWrites() {
        for (Appointment a : new Appointment[]{initial.cancel(1, author, null, now),
                initial.complete(1, doctor, "Ok", now)}) {
            assertThatThrownBy(() -> a.complete(2, doctor, "Ok", now)).isInstanceOf(AppointmentException.class);
            assertThatThrownBy(() -> a.cancel(2, author, null, now)).isInstanceOf(AppointmentException.class);
            assertThatThrownBy(() -> a.reschedule(2, doctor, null, now)).isInstanceOf(AppointmentException.class);
        }
    }
}
