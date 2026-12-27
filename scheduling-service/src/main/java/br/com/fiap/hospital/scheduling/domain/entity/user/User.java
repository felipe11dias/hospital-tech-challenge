package br.com.fiap.hospital.scheduling.domain.entity.user;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import br.com.fiap.hospital.scheduling.domain.Guard;
import br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException;

/**
 * Quem acessa o sistema: login, hash da senha, um único perfil e o vínculo com exatamente um
 * cadastro de pessoa (F1 FR-001, FR-013; ADR-013). O nome exibido vem do cadastro, não daqui.
 *
 * <p>Não existe instância inválida: {@link #create} e {@link #restore} passam pela mesma
 * validação, e cada setter revalida o campo que altera. Invariantes: login não vazio e com até 60
 * caracteres; hash de senha não vazio; um perfil; exatamente um vínculo de pessoa. Que o vínculo
 * seja do tipo do perfil não é invariante, porque o banco não o garante: é conferido na emissão do
 * token ({@link #checkPersonMatchesRole}).
 */
public final class User {

    static final int MAX_LOGIN_LENGTH = 60;

    private final UUID id;
    private String login;
    private String passwordHash;
    private Role role;
    private UUID patientId;
    private UUID doctorId;
    private UUID nurseId;
    private final Instant createdAt;
    private final Instant lastUpdatedAt;

    private User(UUID id, Instant createdAt, Instant lastUpdatedAt) {
        this.id = id;
        this.createdAt = createdAt;
        this.lastUpdatedAt = lastUpdatedAt;
    }

    /** Usuário novo, ainda sem id nem auditoria. Na F1 o usuário só nasce pela carga inicial (V1). */
    public static User create(String login, String passwordHash, Role role,
                              UUID patientId, UUID doctorId, UUID nurseId) {
        return fill(new User(null, null, null), login, passwordHash, role, patientId, doctorId, nurseId);
    }

    /** Usuário reconstruído a partir da origem de dados, com id e auditoria conhecidos. */
    public static User restore(UUID id, String login, String passwordHash, Role role,
                               UUID patientId, UUID doctorId, UUID nurseId,
                               Instant createdAt, Instant lastUpdatedAt) {
        User user = new User(Guard.requireNonNull(id, "O usuário precisa de identificação."), createdAt, lastUpdatedAt);
        return fill(user, login, passwordHash, role, patientId, doctorId, nurseId);
    }

    private static User fill(User user, String login, String passwordHash, Role role,
                             UUID patientId, UUID doctorId, UUID nurseId) {
        user.setLogin(login);
        user.changePasswordHash(passwordHash);
        user.setRole(role);
        user.linkPerson(patientId, doctorId, nurseId);
        return user;
    }

    public void setLogin(String login) {
        String validated = Guard.requireNonBlank(login, "O login do usuário é obrigatório.");
        Guard.require(validated.length() <= MAX_LOGIN_LENGTH, "O login do usuário tem no máximo 60 caracteres.");
        this.login = validated;
    }

    /** Recebe o hash já calculado: o domínio não conhece o algoritmo de hashing. */
    public void changePasswordHash(String passwordHash) {
        this.passwordHash = Guard.requireNonBlank(passwordHash, "O usuário precisa do hash da senha.");
    }

    public void setRole(Role role) {
        this.role = Guard.requireNonNull(role, "O usuário precisa de um perfil.");
    }

    /**
     * Troca o vínculo de pessoa. Os três chegam juntos porque a invariante é do conjunto: um e só um
     * deles preenchido (ADR-013).
     */
    public void linkPerson(UUID patientId, UUID doctorId, UUID nurseId) {
        long links = Stream.of(patientId, doctorId, nurseId).filter(Objects::nonNull).count();
        Guard.require(links == 1, "O usuário precisa estar vinculado a exatamente um cadastro de pessoa.");
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.nurseId = nurseId;
    }

    /**
     * Confere que o usuário está vinculado a um cadastro do tipo do seu perfil: o PATIENT a um
     * paciente, o DOCTOR a um médico, o NURSE a um enfermeiro (F1 FR-013; research R5). O
     * banco garante um vínculo só, mas não enxerga o perfil, que está em outra tabela.
     *
     * @throws InconsistentDataException se o vínculo não for do tipo do perfil
     */
    public void checkPersonMatchesRole() {
        UUID personId = switch (role) {
            case PATIENT -> patientId;
            case DOCTOR -> doctorId;
            case NURSE -> nurseId;
        };
        if (personId == null) {
            throw new InconsistentDataException("O usuário " + id + " tem o perfil " + role
                    + " e não está vinculado a um cadastro desse tipo.");
        }
    }

    /**
     * O cadastro de paciente a que o token do usuário se refere (F1 FR-005; research R5): o
     * {@code patientId} para o perfil PATIENT, vazio para os demais.
     *
     * @throws InconsistentDataException se o usuário for PATIENT e não estiver vinculado a um
     *         cadastro de paciente, o que o banco não consegue impedir
     */
    public Optional<UUID> patientIdentification() {
        if (role != Role.PATIENT) {
            return Optional.empty();
        }
        if (patientId == null) {
            throw new InconsistentDataException(
                    "O usuário " + id + " tem o perfil PATIENT e não está vinculado a um cadastro de paciente.");
        }
        return Optional.of(patientId);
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

    public Role getRole() {
        return role;
    }

    /** Vínculo com o cadastro de paciente, ou {@code null}. */
    public UUID getPatientId() {
        return patientId;
    }

    /** Vínculo com o cadastro de médico, ou {@code null}. */
    public UUID getDoctorId() {
        return doctorId;
    }

    /** Vínculo com o cadastro de enfermeiro, ou {@code null}. */
    public UUID getNurseId() {
        return nurseId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
}
