package br.com.fiap.hospital.scheduling.application.usecase.appointment;

import java.util.UUID;
import java.time.Clock;
import br.com.fiap.hospital.scheduling.application.gateway.IAnnouncementGateway;
import br.com.fiap.hospital.scheduling.application.gateway.IAppointmentGateway;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public final class CancelAppointmentUseCase {
    private final IAppointmentGateway appointments;
    private final IAnnouncementGateway announcements;
    private final Clock clock;

    private CancelAppointmentUseCase(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        this.appointments = appointments;
        this.announcements = announcements;
        this.clock = clock;
    }

    public static CancelAppointmentUseCase create(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        return new CancelAppointmentUseCase(appointments, announcements, clock);
    }

    public Appointment run(UUID id, int version, UUID userId, String reason) {
        var appointment = appointments.find(id).cancel(version, userId, reason, clock.instant());
        appointments.save(appointment);
        announcements.register(appointment);
        return appointment;
    }
}
