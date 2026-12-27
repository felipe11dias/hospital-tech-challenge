package br.com.fiap.hospital.scheduling.adapter.gateway;

import java.util.UUID;
import br.com.fiap.hospital.scheduling.adapter.datasource.IAppointmentDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.AppointmentData;
import br.com.fiap.hospital.scheduling.application.gateway.IAppointmentGateway;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.*;

public final class AppointmentGateway implements IAppointmentGateway {
    private final IAppointmentDataSource source;

    public AppointmentGateway(IAppointmentDataSource source) {
        this.source = source;
    }

    public Appointment find(UUID id) {
        var a = source.find(id);
        var encounter = a.notes() == null ? null : new Encounter(a.encounterDoctorId(), a.notes(), a.recordedAt());
        return new Appointment(a.id(), a.patientId(), a.doctorId(), a.scheduledAt(),
                a.reason(), a.registeredByUserId(), a.version(), AppointmentStatus.valueOf(a.status()),
                a.cancelledByUserId(), a.cancelledAt(), a.cancellationReason(), encounter);
    }

    public UUID doctorFor(UUID user) {
        return source.doctorFor(user);
    }

    public void save(Appointment a) {
        var e = a.encounter();
        source.save(new AppointmentData(a.id(), a.patientId(), a.doctorId(), a.scheduledAt(),
                a.reason(), a.registeredByUserId(), a.version(), a.status().name(),
                a.cancelledByUserId(), a.cancelledAt(), a.cancellationReason(),
                e == null ? null : e.doctorId(), e == null ? null : e.notes(), e == null ? null : e.recordedAt()));
    }
}
