package br.com.fiap.hospital.scheduling.adapter.datasource;

import java.util.UUID;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.AppointmentData;

public interface IAppointmentDataSource {
    AppointmentData find(UUID id);
    UUID doctorFor(UUID user);
    void save(AppointmentData appointment);
    void register(UUID appointmentId);
}
