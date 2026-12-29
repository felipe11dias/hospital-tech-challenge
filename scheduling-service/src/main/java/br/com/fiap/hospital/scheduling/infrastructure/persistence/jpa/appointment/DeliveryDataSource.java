package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.appointment;

import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import br.com.fiap.hospital.scheduling.adapter.datasource.IDeliveryDataSource;
import br.com.fiap.hospital.scheduling.adapter.datasource.data.DeliveryData;

@Repository
public class DeliveryDataSource implements IDeliveryDataSource {
    private final JdbcTemplate db;
    private final TransactionTemplate transactions;

    public DeliveryDataSource(JdbcTemplate db, TransactionTemplate transactions) {
        this.db = db;
        this.transactions = transactions;
    }

    public void drain(String channel, Consumer<DeliveryData> send) {
        for (int i = 0; i < 100; i++) {
            if (!Boolean.TRUE.equals(transactions.execute(tx -> deliverNext(channel, send)))) {
                break;
            }
        }
    }

    // Uma transação por entrega. Versões posteriores aguardam a confirmação da anterior no canal.
    private boolean deliverNext(String channel, Consumer<DeliveryData> send) {
        var rows = db.query("""
                SELECT e.id, e.appointment_id, e.type, e.payload
                FROM event_delivery d JOIN published_event e ON e.id=d.event_id
                WHERE d.channel=? AND d.status='PENDING' AND NOT EXISTS (
                    SELECT 1 FROM published_event prior JOIN event_delivery p ON p.event_id=prior.id
                    WHERE prior.appointment_id=e.appointment_id AND prior.version < e.version
                      AND p.channel=d.channel AND p.status='PENDING')
                ORDER BY e.occurred_at, e.id LIMIT 1 FOR UPDATE OF d SKIP LOCKED
                """, (rs, n) -> new DeliveryData(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                        rs.getString(3), rs.getString(4)), channel);
        if (rows.isEmpty()) {
            return false;
        }
        var event = rows.getFirst();
        try {
            send.accept(event);
        } catch (RuntimeException failure) {
            db.update("""
                    UPDATE event_delivery SET attempts=attempts+1, last_error=?
                    WHERE event_id=? AND channel=?
                    """, failure.getClass().getSimpleName(), event.eventId(), channel);
            return false;
        }
        db.update("""
                UPDATE event_delivery SET attempts=attempts+1, last_error=NULL, status='PUBLISHED',
                    delivered_at=clock_timestamp() WHERE event_id=? AND channel=?
                """, event.eventId(), channel);
        return true;
    }
}
