package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/**
 * Tabela {@code usuario} da V1 (data-model.md, Usuario.login, Usuario.senhaHash e os três vínculos).
 * Os vínculos de pessoa são colunas UUID, sem entidade de pessoa nesta sprint (research R13). A
 * auditoria não é mapeada: na F1 o usuário só é lido, e o {@code ddl-auto: validate} confere só o
 * que está mapeado.
 */
@Entity
@Immutable
@Table(name = "usuario")
public class UsuarioJpaEntity {

    @Id
    private UUID id;

    @Column(name = "login", nullable = false, length = 60)
    private String login;

    @Column(name = "senha_hash", nullable = false)
    private String senhaHash;

    @Column(name = "paciente_id")
    private UUID pacienteId;

    @Column(name = "medico_id")
    private UUID medicoId;

    @Column(name = "enfermeiro_id")
    private UUID enfermeiroId;

    /** Um perfil por usuário (uk_usuario_perfil_usuario); a tabela de ligação admite mais, se o ADR-013 mudar. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "usuario_perfil",
            joinColumns = @JoinColumn(name = "usuario_id"),
            inverseJoinColumns = @JoinColumn(name = "perfil_id"))
    private Set<PerfilJpaEntity> perfis = new HashSet<>();

    protected UsuarioJpaEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public UUID getPacienteId() {
        return pacienteId;
    }

    public UUID getMedicoId() {
        return medicoId;
    }

    public UUID getEnfermeiroId() {
        return enfermeiroId;
    }

    public Set<PerfilJpaEntity> getPerfis() {
        return Set.copyOf(perfis);
    }
}
