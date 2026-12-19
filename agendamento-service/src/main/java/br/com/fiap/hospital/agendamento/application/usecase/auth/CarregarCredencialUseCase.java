package br.com.fiap.hospital.agendamento.application.usecase.auth;

import java.util.Objects;
import java.util.Optional;

import br.com.fiap.hospital.agendamento.application.dto.CredencialDTO;
import br.com.fiap.hospital.agendamento.application.gateway.IUsuarioGateway;

/**
 * Entrega à autenticação a credencial de um login: hash da senha e perfil (F1 FR-002; research R1).
 * Quem compara a senha é a cadeia Basic, do lado de fora; login inexistente devolve vazio, e a
 * resposta para quem pediu é a mesma da senha errada (FR-009).
 */
public final class CarregarCredencialUseCase {

    private final IUsuarioGateway usuarios;

    private CarregarCredencialUseCase(IUsuarioGateway usuarios) {
        this.usuarios = Objects.requireNonNull(usuarios, "Gateway de usuários inválido");
    }

    public static CarregarCredencialUseCase create(IUsuarioGateway usuarios) {
        return new CarregarCredencialUseCase(usuarios);
    }

    public Optional<CredencialDTO> run(String login) {
        if (login == null || login.isBlank()) {
            return Optional.empty();
        }
        return usuarios.buscarPorLogin(login)
                .map(usuario -> new CredencialDTO(usuario.login(), usuario.senhaHash(), usuario.perfil()));
    }
}
