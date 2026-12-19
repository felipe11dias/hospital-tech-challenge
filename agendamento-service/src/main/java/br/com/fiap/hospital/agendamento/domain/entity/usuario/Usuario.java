package br.com.fiap.hospital.agendamento.domain.entity.usuario;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import br.com.fiap.hospital.agendamento.domain.exception.DadosInconsistentesException;

/**
 * Quem acessa o sistema: login, hash da senha, um único perfil e o vínculo com exatamente um
 * cadastro de pessoa (F1 FR-001, FR-013; ADR-013). O nome exibido vem do cadastro, não daqui.
 *
 * <p>O usuário nasce por migração, nunca pela API (F1, fora do escopo): por isso a única fábrica
 * é {@link #reconstituir}, que recusa um estado que o banco não deveria ter guardado.
 */
public final class Usuario {

    static final int TAMANHO_MAXIMO_DO_LOGIN = 60;

    private final UUID id;
    private final String login;
    private final String senhaHash;
    private final Perfil perfil;
    private final UUID pacienteId;
    private final UUID medicoId;
    private final UUID enfermeiroId;

    private Usuario(UUID id, String login, String senhaHash, Perfil perfil,
                    UUID pacienteId, UUID medicoId, UUID enfermeiroId) {
        this.id = id;
        this.login = login;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.pacienteId = pacienteId;
        this.medicoId = medicoId;
        this.enfermeiroId = enfermeiroId;
    }

    /**
     * Recria um usuário já gravado, conferindo as invariantes que valem sempre.
     *
     * @throws IllegalArgumentException se o login for vazio ou maior que 60 caracteres, se faltar
     *         identificação, hash ou perfil, ou se o usuário não tiver exatamente um vínculo de pessoa
     */
    public static Usuario reconstituir(UUID id, String login, String senhaHash, Perfil perfil,
                                       UUID pacienteId, UUID medicoId, UUID enfermeiroId) {
        Objects.requireNonNull(id, "O usuário precisa de identificação.");
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("O login do usuário é obrigatório.");
        }
        if (login.length() > TAMANHO_MAXIMO_DO_LOGIN) {
            throw new IllegalArgumentException("O login do usuário tem no máximo 60 caracteres.");
        }
        if (senhaHash == null || senhaHash.isBlank()) {
            throw new IllegalArgumentException("O usuário precisa do hash da senha.");
        }
        Objects.requireNonNull(perfil, "O usuário precisa de um perfil.");
        long vinculos = Stream.of(pacienteId, medicoId, enfermeiroId).filter(Objects::nonNull).count();
        if (vinculos != 1) {
            throw new IllegalArgumentException("O usuário precisa estar vinculado a exatamente um cadastro de pessoa.");
        }
        return new Usuario(id, login, senhaHash, perfil, pacienteId, medicoId, enfermeiroId);
    }

    public UUID id() {
        return id;
    }

    public String login() {
        return login;
    }

    public String senhaHash() {
        return senhaHash;
    }

    public Perfil perfil() {
        return perfil;
    }

    public Optional<UUID> pacienteId() {
        return Optional.ofNullable(pacienteId);
    }

    public Optional<UUID> medicoId() {
        return Optional.ofNullable(medicoId);
    }

    public Optional<UUID> enfermeiroId() {
        return Optional.ofNullable(enfermeiroId);
    }

    /**
     * Confere que o usuário está vinculado a um cadastro do tipo do seu perfil: o PACIENTE a um
     * paciente, o MEDICO a um médico, o ENFERMEIRO a um enfermeiro (F1 FR-013; research R5). O
     * banco garante um vínculo só, mas não enxerga o perfil, que está em outra tabela.
     *
     * @throws DadosInconsistentesException se o vínculo não for do tipo do perfil
     */
    public void conferirCadastroDoPerfil() {
        UUID cadastro = switch (perfil) {
            case PACIENTE -> pacienteId;
            case MEDICO -> medicoId;
            case ENFERMEIRO -> enfermeiroId;
        };
        if (cadastro == null) {
            throw new DadosInconsistentesException("O usuário " + id + " tem o perfil " + perfil
                    + " e não está vinculado a um cadastro desse tipo.");
        }
    }

    /**
     * O cadastro de paciente a que o token do usuário se refere (F1 FR-005; research R5): o
     * {@code pacienteId} para o perfil PACIENTE, vazio para os demais.
     *
     * @throws DadosInconsistentesException se o usuário for PACIENTE e não estiver vinculado a um
     *         cadastro de paciente, o que o banco não consegue impedir
     */
    public Optional<UUID> identificacaoDePaciente() {
        if (perfil != Perfil.PACIENTE) {
            return Optional.empty();
        }
        if (pacienteId == null) {
            throw new DadosInconsistentesException(
                    "O usuário " + id + " tem o perfil PACIENTE e não está vinculado a um cadastro de paciente.");
        }
        return Optional.of(pacienteId);
    }

    @Override
    public boolean equals(Object outro) {
        return outro instanceof Usuario usuario && id.equals(usuario.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Usuario[id=" + id + ", login=" + login + ", perfil=" + perfil + "]";
    }
}
