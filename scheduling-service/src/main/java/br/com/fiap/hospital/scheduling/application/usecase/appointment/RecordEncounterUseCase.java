package br.com.fiap.hospital.scheduling.application.usecase.appointment;

import java.util.UUID;
import java.time.Clock;
import br.com.fiap.hospital.scheduling.application.gateway.IAnnouncementGateway;
import br.com.fiap.hospital.scheduling.application.gateway.IAppointmentGateway;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public final class RecordEncounterUseCase {
    private final IAppointmentGateway appointments;
    private final IAnnouncementGateway announcements;
    private final Clock clock;

    private RecordEncounterUseCase(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        this.appointments = appointments;
        this.announcements = announcements;
        this.clock = clock;
    }

    public static RecordEncounterUseCase create(IAppointmentGateway appointments, IAnnouncementGateway announcements, Clock clock) {
        return new RecordEncounterUseCase(appointments, announcements, clock);
    }

    public Appointment run(UUID id, int version, UUID userId, String notes) {
        var appointment = appointments.find(id).complete(version, appointments.doctorFor(userId), notes, clock.instant());
        appointments.save(appointment);
        announcements.register(appointment);
        return appointment;
    }
}
