package br.com.fiap.hospital.scheduling.infrastructure.messaging.kafka;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import br.com.fiap.hospital.scheduling.adapter.datasource.IDeliveryDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.DeliveryData;
import br.com.fiap.hospital.scheduling.infrastructure.messaging.ChannelPublisher;

@Component
public class AnnouncementPublisherKafka extends ChannelPublisher {
    private final KafkaTemplate<String, String> kafka;

    public AnnouncementPublisherKafka(IDeliveryDataSource deliveries, KafkaTemplate<String, String> kafka) {
        super(deliveries, "KAFKA");
        this.kafka = kafka;
    }

    @Override
    protected void send(DeliveryData event) {
        var message = new ProducerRecord<>("hospital.appointments.events",
                event.appointmentId().toString(), event.payload());
        message.headers().add("eventId", event.eventId().toString().getBytes(StandardCharsets.UTF_8));
        message.headers().add("type", event.type().getBytes(StandardCharsets.UTF_8));
        try {
            kafka.send(message).get(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
