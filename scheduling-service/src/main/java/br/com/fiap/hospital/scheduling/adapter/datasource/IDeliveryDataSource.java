package br.com.fiap.hospital.scheduling.adapter.datasource;

import java.util.function.Consumer;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.DeliveryData;

public interface IDeliveryDataSource {
    void drain(String channel, Consumer<DeliveryData> send);
}
