package br.com.fiap.hospital.scheduling.adapter.controller;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import br.com.fiap.hospital.scheduling.adapter.datasource.IAppointmentDataSource;
import br.com.fiap.hospital.scheduling.adapter.gateway.AppointmentGateway;
import br.com.fiap.hospital.scheduling.adapter.presenter.AppointmentPresenter;
import br.com.fiap.hospital.scheduling.adapter.presenter.view.AppointmentView;
import br.com.fiap.hospital.scheduling.adapter.service.IAnnouncementPublisher;
import br.com.fiap.hospital.scheduling.application.gateway.*;
import br.com.fiap.hospital.scheduling.application.usecase.appointment.*;

public final class AppointmentController {
    private final IAppointmentGateway appointments;
    private final IAnnouncementGateway announcements;
    private final IUnitOfWork work;
    private final List<IAnnouncementPublisher> publishers;
    private final Clock clock;

    public AppointmentController(IAppointmentDataSource source, IUnitOfWork work,
            List<IAnnouncementPublisher> publishers, Clock clock) {
        appointments = new AppointmentGateway(source);
        announcements = appointment -> source.register(appointment.id());
        this.work = work;
        this.publishers = List.copyOf(publishers);
        this.clock = clock;
    }

    public AppointmentView schedule(UUID patientId, UUID doctorId, Instant scheduledAt, String reason, UUID userId) {
        var useCase = ScheduleAppointmentUseCase.create(appointments, announcements, clock);
        var result = work.execute(() -> useCase.run(patientId, doctorId, scheduledAt, reason, userId));
        publishers.forEach(IAnnouncementPublisher::publishPending);
        return AppointmentPresenter.view(result);
    }

    public AppointmentView find(UUID id) {
        var useCase = FindAppointmentUseCase.create(appointments);
        var result = work.execute(() -> useCase.run(id));
        return AppointmentPresenter.view(result);
    }

    public AppointmentView reschedule(UUID id, int version, UUID doctorId, Instant scheduledAt) {
        var useCase = RescheduleAppointmentUseCase.create(appointments, announcements, clock);
        var result = work.execute(() -> useCase.run(id, version, doctorId, scheduledAt));
        publishers.forEach(IAnnouncementPublisher::publishPending);
        return AppointmentPresenter.view(result);
    }

    public AppointmentView cancel(UUID id, int version, UUID userId, String reason) {
        var useCase = CancelAppointmentUseCase.create(appointments, announcements, clock);
        var result = work.execute(() -> useCase.run(id, version, userId, reason));
        publishers.forEach(IAnnouncementPublisher::publishPending);
        return AppointmentPresenter.view(result);
    }

    public AppointmentView recordEncounter(UUID id, int version, UUID userId, String notes) {
        var useCase = RecordEncounterUseCase.create(appointments, announcements, clock);
        var result = work.execute(() -> useCase.run(id, version, userId, notes));
        publishers.forEach(IAnnouncementPublisher::publishPending);
        return AppointmentPresenter.view(result);
    }
}
