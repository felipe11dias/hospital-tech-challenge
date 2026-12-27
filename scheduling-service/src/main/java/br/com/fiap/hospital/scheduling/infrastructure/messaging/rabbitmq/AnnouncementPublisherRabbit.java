package br.com.fiap.hospital.scheduling.infrastructure.messaging.rabbitmq;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import br.com.fiap.hospital.scheduling.adapter.datasource.IDeliveryDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.DeliveryData;
import br.com.fiap.hospital.scheduling.infrastructure.messaging.ChannelPublisher;

@Component
public class AnnouncementPublisherRabbit extends ChannelPublisher {
    private final RabbitTemplate rabbit;

    public AnnouncementPublisherRabbit(IDeliveryDataSource deliveries, RabbitTemplate rabbit) {
        super(deliveries, "RABBITMQ");
        this.rabbit = rabbit;
    }

    @Override
    protected void send(DeliveryData event) {
        var receipt = new CorrelationData(event.eventId().toString());
        var message = MessageBuilder.withBody(event.payload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setHeader("eventId", event.eventId().toString()).setHeader("type", event.type()).build();
        String key = "appointment." + event.type().substring("APPOINTMENT_".length()).toLowerCase(Locale.ROOT);
        rabbit.send("hospital.appointments", key, message, receipt);
        try {
            if (!receipt.getFuture().get(5, TimeUnit.SECONDS).ack() || receipt.getReturned() != null) {
                throw new IllegalStateException("O RabbitMQ não confirmou o roteamento.");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
