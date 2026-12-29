package br.com.fiap.hospital.scheduling.infrastructure.main;

import java.time.Clock;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import br.com.fiap.hospital.scheduling.adapter.controller.AppointmentController;
import br.com.fiap.hospital.scheduling.adapter.datasource.IAppointmentDataSource;
import br.com.fiap.hospital.scheduling.adapter.service.IAnnouncementPublisher;
import br.com.fiap.hospital.scheduling.application.gateway.IUnitOfWork;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class AppointmentConfig {
    @Bean
    AppointmentController appointmentController(IAppointmentDataSource source, IUnitOfWork work,
            List<IAnnouncementPublisher> publishers, Clock clock) {
        return new AppointmentController(source, work, publishers, clock);
    }
}
