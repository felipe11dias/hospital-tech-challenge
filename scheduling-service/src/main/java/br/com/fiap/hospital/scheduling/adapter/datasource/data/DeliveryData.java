package br.com.fiap.hospital.scheduling.adapter.datasource.data;

import java.util.UUID;

public record DeliveryData(UUID eventId, UUID appointmentId, String type, String payload) {}
