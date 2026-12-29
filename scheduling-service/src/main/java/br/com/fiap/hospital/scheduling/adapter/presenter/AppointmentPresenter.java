package br.com.fiap.hospital.scheduling.adapter.presenter;

import br.com.fiap.hospital.scheduling.adapter.presenter.view.AppointmentView;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public final class AppointmentPresenter {
    private AppointmentPresenter() {}

    public static AppointmentView view(Appointment a) {
        var e = a.encounter();
        return new AppointmentView(a.id(), a.patientId(), a.doctorId(), a.scheduledAt(),
                a.reason(), a.registeredByUserId(), a.version(), a.status().name(),
                a.cancelledByUserId(), a.cancelledAt(), a.cancellationReason(),
                e == null ? null : e.doctorId(), e == null ? null : e.notes(), e == null ? null : e.recordedAt());
    }
}
