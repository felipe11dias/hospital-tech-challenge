package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.audit;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * Colunas de auditoria comuns às tabelas do agendamento ({@code created_at},
 * {@code last_updated_at}, {@code created_by}, {@code last_updated_by}; docs/db).
 *
 * <p>Auditoria é metadado de gravação, não regra de negócio: nenhuma invariante do domínio
 * depende de quando ou por quem uma linha foi escrita. Na F1 as tabelas mapeadas só são lidas (o
 * usuário nasce pela carga inicial), por isso as colunas não são atualizáveis por aqui. A primeira
 * escrita (Sprint 2) liga o {@code AuditingEntityListener}, com o instante vindo do {@code Clock}
 * da aplicação e o autor do usuário autenticado.
 */
@MappedSuperclass
public abstract class AuditableJpaEntity {

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_updated_at", nullable = false, insertable = false, updatable = false)
    private Instant lastUpdatedAt;

    @Column(name = "created_by", nullable = false, length = 60, insertable = false, updatable = false)
    private String createdBy;

    @Column(name = "last_updated_by", nullable = false, length = 60, insertable = false, updatable = false)
    private String lastUpdatedBy;

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getLastUpdatedBy() {
        return lastUpdatedBy;
    }
}
