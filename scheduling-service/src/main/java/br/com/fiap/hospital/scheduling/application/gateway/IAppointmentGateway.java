package br.com.fiap.hospital.scheduling.application.gateway;

import java.util.UUID;
import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public interface IAppointmentGateway {
    Appointment find(UUID id);
    UUID doctorFor(UUID user);
    void save(Appointment appointment);
}
