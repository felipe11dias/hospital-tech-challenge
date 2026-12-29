package br.com.fiap.hospital.scheduling.application.usecase.appointment;

import java.util.UUID;
import java.time.Clock;
import java.time.Instant;
import br.com.fiap.hospital.scheduling.application.gateway.IAnnouncementGateway;
import br.com.fiap.hospital.scheduling.application.gateway.IAppointmentGateway;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public final class RescheduleAppointmentUseCase {
    private final IAppointmentGateway appointments;
    private final IAnnouncementGateway announcements;
    private final Clock clock;

    private RescheduleAppointmentUseCase(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        this.appointments = appointments;
        this.announcements = announcements;
        this.clock = clock;
    }

    public static RescheduleAppointmentUseCase create(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        return new RescheduleAppointmentUseCase(appointments, announcements, clock);
    }

    public Appointment run(UUID id, int version, UUID doctorId, Instant scheduledAt) {
        var appointment = appointments.find(id).reschedule(version, doctorId, scheduledAt, clock.instant());
        appointments.save(appointment);
        announcements.register(appointment);
        return appointment;
    }
}
