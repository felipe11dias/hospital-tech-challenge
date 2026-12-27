package br.com.fiap.hospital.scheduling.infrastructure.messaging.rabbitmq;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RabbitConfig {
    @Bean
    TopicExchange appointmentsExchange() {
        return new TopicExchange("hospital.appointments", true, false);
    }
}
