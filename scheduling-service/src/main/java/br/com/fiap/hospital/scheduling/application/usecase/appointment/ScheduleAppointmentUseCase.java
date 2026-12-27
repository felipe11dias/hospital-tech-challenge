package br.com.fiap.hospital.scheduling.application.usecase.appointment;

import java.util.UUID;
import java.time.Clock;
import java.time.Instant;
import br.com.fiap.hospital.scheduling.application.gateway.IAnnouncementGateway;
import br.com.fiap.hospital.scheduling.application.gateway.IAppointmentGateway;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public final class ScheduleAppointmentUseCase {
    private final IAppointmentGateway appointments;
    private final IAnnouncementGateway announcements;
    private final Clock clock;

    private ScheduleAppointmentUseCase(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        this.appointments = appointments;
        this.announcements = announcements;
        this.clock = clock;
    }

    public static ScheduleAppointmentUseCase create(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        return new ScheduleAppointmentUseCase(appointments, announcements, clock);
    }

    public Appointment run(UUID patientId, UUID doctorId, Instant scheduledAt, String reason, UUID userId) {
        var appointment = Appointment.schedule(patientId, doctorId, scheduledAt, reason, userId, clock.instant());
        appointments.save(appointment);
        announcements.register(appointment);
        return appointment;
    }
}
