package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa;

import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import br.com.fiap.hospital.scheduling.application.gateway.IUnitOfWork;

@Component
public class TransactionalUnitOfWork implements IUnitOfWork {
    private final TransactionTemplate transactions;

    public TransactionalUnitOfWork(TransactionTemplate transactions) {
        this.transactions = transactions;
    }

    public <T> T execute(Supplier<T> operation) {
        return transactions.execute(status -> operation.get());
    }
}
