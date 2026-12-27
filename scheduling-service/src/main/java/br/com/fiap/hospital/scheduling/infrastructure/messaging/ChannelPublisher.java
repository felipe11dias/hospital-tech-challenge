package br.com.fiap.hospital.scheduling.infrastructure.messaging;

import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import br.com.fiap.hospital.scheduling.adapter.datasource.IDeliveryDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.DeliveryData;
import br.com.fiap.hospital.scheduling.adapter.service.IAnnouncementPublisher;

/** O caminho rápido só é chamado depois do commit. Cada canal tem seu próprio trabalhador. */
public abstract class ChannelPublisher implements IAnnouncementPublisher {
    private final AtomicBoolean running = new AtomicBoolean();
    private final IDeliveryDataSource deliveries;
    private final String channel;

    protected ChannelPublisher(IDeliveryDataSource deliveries, String channel) {
        this.deliveries = deliveries;
        this.channel = channel;
    }

    @Scheduled(fixedDelay = 5000, initialDelay = 5000)
    public void publishPending() {
        if (running.compareAndSet(false, true)) {
            Thread.startVirtualThread(() -> {
                try {
                    deliveries.drain(channel, this::send);
                } catch (RuntimeException failure) {
                    LoggerFactory.getLogger(getClass()).warn("Falha na varredura de {}", channel, failure);
                } finally {
                    running.set(false);
                }
            });
        }
    }

    protected abstract void send(DeliveryData event);
}
