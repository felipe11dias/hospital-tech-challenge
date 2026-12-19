package br.com.fiap.hospital.agendamento.adapter.controller;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

import br.com.fiap.hospital.agendamento.adapter.datasource.IUsuarioDataSource;
import br.com.fiap.hospital.agendamento.adapter.gateway.TokenGateway;
import br.com.fiap.hospital.agendamento.adapter.gateway.UsuarioGateway;
import br.com.fiap.hospital.agendamento.adapter.presenter.AuthPresenter;
import br.com.fiap.hospital.agendamento.adapter.presenter.view.CredencialView;
import br.com.fiap.hospital.agendamento.adapter.presenter.view.TokenView;
import br.com.fiap.hospital.agendamento.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.agendamento.application.usecase.auth.CarregarCredencialUseCase;
import br.com.fiap.hospital.agendamento.application.usecase.auth.EmitirTokenUseCase;

/**
 * Controller de adaptação da autenticação. Recebe por interface a origem dos usuários e o
 * codificador do token, e monta com eles os gateways e o caso de uso de cada operação, como na
 * referência da Fase 2 (docs/arquitetura/agendamento-arquitetura-limpa.md, "Fluxo: obter token").
 */
public final class AuthController {

    private final IUsuarioDataSource usuarios;
    private final ITokenEncoder codificador;
    private final Clock relogio;

    private AuthController(IUsuarioDataSource usuarios, ITokenEncoder codificador, Clock relogio) {
        this.usuarios = Objects.requireNonNull(usuarios, "Origem de dados de usuário inválida");
        this.codificador = Objects.requireNonNull(codificador, "Codificador de token inválido");
        this.relogio = Objects.requireNonNull(relogio, "Relógio inválido");
    }

    public static AuthController create(IUsuarioDataSource usuarios, ITokenEncoder codificador, Clock relogio) {
        return new AuthController(usuarios, codificador, relogio);
    }

    /** A credencial de um login para a cadeia Basic conferir a senha; vazia se o login não existir. */
    public Optional<CredencialView> credencialDe(String login) {
        return CarregarCredencialUseCase.create(UsuarioGateway.create(usuarios))
                .run(login)
                .map(AuthPresenter::credencial);
    }

    /** O token de quem a cadeia Basic acabou de autenticar. */
    public TokenView emitir(String login) {
        var caso = EmitirTokenUseCase.create(UsuarioGateway.create(usuarios), TokenGateway.create(codificador), relogio);
        return AuthPresenter.token(caso.run(login));
    }
}
