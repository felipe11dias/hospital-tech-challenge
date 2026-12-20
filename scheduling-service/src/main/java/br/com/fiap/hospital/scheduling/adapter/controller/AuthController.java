package br.com.fiap.hospital.scheduling.adapter.controller;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import br.com.fiap.hospital.scheduling.adapter.datasource.IUserDataSource;
import br.com.fiap.hospital.scheduling.adapter.gateway.TokenGateway;
import br.com.fiap.hospital.scheduling.adapter.gateway.UserGateway;
import br.com.fiap.hospital.scheduling.adapter.presenter.AuthPresenter;
import br.com.fiap.hospital.scheduling.adapter.presenter.view.CredentialView;
import br.com.fiap.hospital.scheduling.adapter.presenter.view.TokenView;
import br.com.fiap.hospital.scheduling.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.scheduling.application.usecase.auth.LoadCredentialUseCase;
import br.com.fiap.hospital.scheduling.application.usecase.auth.IssueTokenUseCase;

/**
 * Controller de adaptação da autenticação. Recebe por interface a origem dos usuários e o
 * codificador do token, e monta com eles os gateways e o caso de uso de cada operação, como na
 * referência da Fase 2 (docs/arquitetura/agendamento-arquitetura-limpa.md, "Fluxo: obter token").
 */
public final class AuthController {

    private final IUserDataSource users;
    private final ITokenEncoder encoder;
    private final Clock clock;

    private AuthController(IUserDataSource users, ITokenEncoder encoder, Clock clock) {
        this.users = Objects.requireNonNull(users, "Origem de dados de usuário inválida");
        this.encoder = Objects.requireNonNull(encoder, "Codificador de token inválido");
        this.clock = Objects.requireNonNull(clock, "Relógio inválido");
    }

    public static AuthController create(IUserDataSource users, ITokenEncoder encoder, Clock clock) {
        return new AuthController(users, encoder, clock);
    }

    /** A credencial de um login para a cadeia Basic conferir a senha; vazia se o login não existir. */
    public Optional<CredentialView> credentialOf(String login) {
        return LoadCredentialUseCase.create(UserGateway.create(users))
                .run(login)
                .map(AuthPresenter::credential);
    }

    /** O token de quem a cadeia Basic acabou de autenticar. */
    public TokenView issue(String login) {
        var useCase = IssueTokenUseCase.create(UserGateway.create(users), TokenGateway.create(encoder), clock);
        return AuthPresenter.token(useCase.run(login));
    }
}
