package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.audit.AuditableJpaEntity;

/** Tabela {@code role} da V1: o nome com o prefixo {@code ROLE_} (data-model.md), com a auditoria herdada. */
@Entity
@Immutable
@Table(name = "role")
public class RoleJpaEntity extends AuditableJpaEntity {

    @Id
    private UUID id;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    protected RoleJpaEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
