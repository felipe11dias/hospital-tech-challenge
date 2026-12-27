package br.com.fiap.hospital.scheduling.application.gateway;

import java.util.function.Supplier;

public interface IUnitOfWork {
    <T> T execute(Supplier<T> operation);
}
