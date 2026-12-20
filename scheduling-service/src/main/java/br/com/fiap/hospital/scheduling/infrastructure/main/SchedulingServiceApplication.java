package br.com.fiap.hospital.scheduling.infrastructure.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada do serviço.
 *
 * <p>Fica em {@code infrastructure.main}: o Spring só existe na camada mais externa
 * (ADR-002), e a varredura de componentes começa em {@code infrastructure}.
 */
@SpringBootApplication(scanBasePackages = "br.com.fiap.hospital.scheduling.infrastructure")
public class SchedulingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SchedulingServiceApplication.class, args);
    }
}
