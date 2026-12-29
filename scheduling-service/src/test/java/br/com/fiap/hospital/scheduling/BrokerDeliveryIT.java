package br.com.fiap.hospital.scheduling;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import br.com.fiap.hospital.scheduling.adapter.controller.AppointmentController;
import br.com.fiap.hospital.scheduling.infrastructure.main.SchedulingServiceApplication;
import br.com.fiap.hospital.scheduling.support.TestKeys;
import br.com.fiap.hospital.scheduling.support.TestTokens;

@Testcontainers
@SpringBootTest(classes = SchedulingServiceApplication.class)
class BrokerDeliveryIT {
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");
    @Container static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.4.0");
    @Container static final RabbitMQContainer RABBIT = new RabbitMQContainer("rabbitmq:4-management");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) {
        TestKeys.register(properties);
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        properties.add("spring.rabbitmq.host", RABBIT::getHost);
        properties.add("spring.rabbitmq.port", RABBIT::getAmqpPort);
        properties.add("spring.rabbitmq.username", RABBIT::getAdminUsername);
        properties.add("spring.rabbitmq.password", RABBIT::getAdminPassword);
    }

    @Autowired AppointmentController appointments;
    @Autowired KafkaAdmin kafka;
    @Autowired AmqpAdmin amqp;
    @Autowired RabbitTemplate rabbit;
    @Autowired TopicExchange exchange;
    @Autowired JdbcTemplate db;

    @Test void bothChannelsReceiveSameSnapshotAfterCommit() {
        // Os destinos dos consumidores pertencem ao histórico e às notificações (ADR-006).
        String topic = "hospital.appointments.events";
        kafka.createOrModifyTopics(TopicBuilder.name(topic).partitions(3).replicas(1).compact().build());
        Queue queue = new Queue("test.appointments");
        amqp.declareExchange(exchange);
        amqp.declareQueue(queue);
        amqp.declareBinding(BindingBuilder.bind(queue).to(exchange).with("appointment.*"));

        var result = appointments.schedule(TestTokens.PATIENT_MARIA,
                UUID.fromString("b1000000-0000-4000-8000-000000000001"),
                Instant.now().plusSeconds(3600), null, TestTokens.NURSE_USER);
        await().atMost(Duration.ofSeconds(60)).untilAsserted(() ->
                assertThat(db.queryForObject("SELECT count(*) FROM event_delivery WHERE status='PUBLISHED'",
                        Integer.class)).isEqualTo(2));
        var message = rabbit.receive(queue.getName(), 5000);
        assertThat(message).isNotNull();
        assertThat(message.getMessageProperties().getReceivedRoutingKey()).isEqualTo("appointment.scheduled");
        assertThat(message.getMessageProperties().getHeaders()).containsEntry("type", "APPOINTMENT_SCHEDULED");
        Map<String, Object> config = Map.of("bootstrap.servers", KAFKA.getBootstrapServers(),
                "group.id", "sprint-test", "auto.offset.reset", "earliest");
        try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(topic));
            var record = consumer.poll(Duration.ofSeconds(30)).iterator().next();
            assertThat(record.key()).isEqualTo(result.id().toString());
            assertThat(record.value()).isEqualTo(new String(message.getBody(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }
}
