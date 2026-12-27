package br.com.fiap.hospital.scheduling.application.usecase.auth;

import java.util.Objects;
import java.util.Optional;

import br.com.fiap.hospital.scheduling.application.dto.CredentialDTO;
import br.com.fiap.hospital.scheduling.application.gateway.IUserGateway;

/**
 * Entrega à autenticação a credencial de um login: hash da senha e perfil (F1 FR-002; research R1).
 * Quem compara a senha é a cadeia Basic, do lado de fora; login inexistente devolve vazio, e a
 * resposta para quem pediu é a mesma da senha errada (FR-009).
 */
public final class LoadCredentialUseCase {

    private final IUserGateway users;

    private LoadCredentialUseCase(IUserGateway users) {
        this.users = Objects.requireNonNull(users, "Gateway de usuários inválido");
    }

    public static LoadCredentialUseCase create(IUserGateway users) {
        return new LoadCredentialUseCase(users);
    }

    public Optional<CredentialDTO> run(String login) {
        if (login == null || login.isBlank()) {
            return Optional.empty();
        }
        return users.findByLogin(login)
                .map(user -> new CredentialDTO(user.getLogin(), user.getPasswordHash(), user.getRole()));
    }
}
