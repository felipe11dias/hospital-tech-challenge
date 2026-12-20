package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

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

import br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.audit.AuditableJpaEntity;

/**
 * Tabela {@code user_account} da V1 (data-model.md: login, hash da senha e os três vínculos), com
 * a auditoria herdada de {@link AuditableJpaEntity}. Os vínculos de pessoa são colunas UUID, sem
 * entidade de pessoa nesta sprint (research R13). Na F1 o usuário só é lido.
 */
@Entity
@Immutable
@Table(name = "user_account")
public class UserJpaEntity extends AuditableJpaEntity {

    @Id
    private UUID id;

    @Column(name = "login", nullable = false, length = 60)
    private String login;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "patient_id")
    private UUID patientId;

    @Column(name = "doctor_id")
    private UUID doctorId;

    @Column(name = "nurse_id")
    private UUID nurseId;

    /** Um perfil por usuário (uk_user_role_user); a tabela de ligação admite mais, se o ADR-013 mudar. */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "user_role",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<RoleJpaEntity> roles = new HashSet<>();

    protected UserJpaEntity() {
    }

    public UUID getId() {
        return id;
    }

    public String getLogin() {
        return login;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UUID getPatientId() {
        return patientId;
    }

    public UUID getDoctorId() {
        return doctorId;
    }

    public UUID getNurseId() {
        return nurseId;
    }

    public Set<RoleJpaEntity> getRoles() {
        return Set.copyOf(roles);
    }
}
