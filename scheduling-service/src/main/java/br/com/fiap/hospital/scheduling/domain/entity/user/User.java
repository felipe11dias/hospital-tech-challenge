package br.com.fiap.hospital.scheduling.domain.entity.user;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException;

/**
 * Quem acessa o sistema: login, hash da senha, um único perfil e o vínculo com exatamente um
 * cadastro de pessoa (F1 FR-001, FR-013; ADR-013). O nome exibido vem do cadastro, não daqui.
 *
 * <p>O usuário nasce por migração, nunca pela API (F1, fora do escopo): por isso a única fábrica
 * é {@link #reconstitute}, que recusa um estado que o banco não deveria ter guardado.
 */
public final class User {

    static final int MAX_LOGIN_LENGTH = 60;

    private final UUID id;
    private final String login;
    private final String passwordHash;
    private final Role role;
    private final UUID patientId;
    private final UUID doctorId;
    private final UUID nurseId;

    private User(UUID id, String login, String passwordHash, Role role,
                    UUID patientId, UUID doctorId, UUID nurseId) {
        this.id = id;
        this.login = login;
        this.passwordHash = passwordHash;
        this.role = role;
        this.patientId = patientId;
        this.doctorId = doctorId;
        this.nurseId = nurseId;
    }

    /**
     * Recria um usuário já gravado, conferindo as invariantes que valem sempre.
     *
     * @throws IllegalArgumentException se o login for vazio ou maior que 60 caracteres, se faltar
     *         identificação, hash ou perfil, ou se o usuário não tiver exatamente um vínculo de pessoa
     */
    public static User reconstitute(UUID id, String login, String passwordHash, Role role,
                                       UUID patientId, UUID doctorId, UUID nurseId) {
        Objects.requireNonNull(id, "O usuário precisa de identificação.");
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("O login do usuário é obrigatório.");
        }
        if (login.length() > MAX_LOGIN_LENGTH) {
            throw new IllegalArgumentException("O login do usuário tem no máximo 60 caracteres.");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("O usuário precisa do hash da senha.");
        }
        Objects.requireNonNull(role, "O usuário precisa de um perfil.");
        long links = Stream.of(patientId, doctorId, nurseId).filter(Objects::nonNull).count();
        if (links != 1) {
            throw new IllegalArgumentException("O usuário precisa estar vinculado a exatamente um cadastro de pessoa.");
        }
        return new User(id, login, passwordHash, role, patientId, doctorId, nurseId);
    }

    public UUID id() {
        return id;
    }

    public String login() {
        return login;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public Role role() {
        return role;
    }

    public Optional<UUID> patientId() {
        return Optional.ofNullable(patientId);
    }

    public Optional<UUID> doctorId() {
        return Optional.ofNullable(doctorId);
    }

    public Optional<UUID> nurseId() {
        return Optional.ofNullable(nurseId);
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

    @Override
    public boolean equals(Object other) {
        return other instanceof User user && id.equals(user.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "User[id=" + id + ", login=" + login + ", role=" + role + "]";
    }
}
