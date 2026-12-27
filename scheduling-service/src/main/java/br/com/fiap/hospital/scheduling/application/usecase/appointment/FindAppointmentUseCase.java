package br.com.fiap.hospital.scheduling.application.usecase.appointment;

import java.util.UUID;
import br.com.fiap.hospital.scheduling.application.gateway.IAppointmentGateway;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public final class FindAppointmentUseCase {
    private final IAppointmentGateway appointments;

    private FindAppointmentUseCase(IAppointmentGateway appointments) {
        this.appointments = appointments;
    }

    public static FindAppointmentUseCase create(IAppointmentGateway appointments) {
        return new FindAppointmentUseCase(appointments);
    }

    public Appointment run(UUID id) {
        return appointments.find(id);
    }
}
