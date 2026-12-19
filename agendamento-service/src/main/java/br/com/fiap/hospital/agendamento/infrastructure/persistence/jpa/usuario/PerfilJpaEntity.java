package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/** Tabela {@code perfil} da V1: o nome com o prefixo {@code ROLE_} (data-model.md, Perfil.nome). */
@Entity
@Immutable
@Table(name = "perfil")
public class PerfilJpaEntity {

    @Id
    private UUID id;

    @Column(name = "nome", nullable = false, length = 30)
    private String nome;

    protected PerfilJpaEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }
}
