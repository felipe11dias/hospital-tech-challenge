package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import java.util.Optional;

import br.com.fiap.hospital.agendamento.adapter.presenter.view.CredencialView;

/**
 * O que a cadeia Basic precisa do núcleo: a credencial de um login. Ligada em
 * {@code CompositionConfig} a {@code AuthController::credencialDe}, para que a segurança não
 * conheça casos de uso nem persistência (research R1).
 */
@FunctionalInterface
public interface ICredencialReader {

    Optional<CredencialView> credencialDe(String login);
}
