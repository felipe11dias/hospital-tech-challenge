package br.com.fiap.hospital.scheduling.infrastructure.messaging.kafka;

import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.DeliveryData;

class AnnouncementPublisherKafkaTest {
    @Test void partitionsByAppointmentAndIncludesEventHeaders() {
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        var event = new DeliveryData(UUID.randomUUID(), UUID.randomUUID(), "APPOINTMENT_CANCELLED", "{}");
        when(kafka.send(any(ProducerRecord.class))).thenAnswer(call -> {
            ProducerRecord<String, String> message = call.getArgument(0);
            assertThat(message.topic()).isEqualTo("hospital.appointments.events");
            assertThat(message.key()).isEqualTo(event.appointmentId().toString());
            assertThat(message.headers().lastHeader("eventId").value()).isEqualTo(event.eventId().toString().getBytes());
            assertThat(message.headers().lastHeader("type").value()).isEqualTo(event.type().getBytes());
            return CompletableFuture.completedFuture(null);
        });
        new AnnouncementPublisherKafka(null, kafka).send(event);
        verify(kafka).send(any(ProducerRecord.class));
    }
}
