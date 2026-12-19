package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Aponta o Spring Data para este pacote. A classe de aplicação fica em {@code infrastructure.main}
 * (ADR-002), e a varredura automática de entidades e repositórios só olharia ali.
 */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = JpaConfig.class)
@EntityScan(basePackageClasses = JpaConfig.class)
public class JpaConfig {
}
