package br.com.fiap.hospital.scheduling.application.gateway;

import br.com.fiap.hospital.scheduling.domain.entity.appointment.Appointment;

public interface IAnnouncementGateway {
    void register(Appointment appointment);
}
