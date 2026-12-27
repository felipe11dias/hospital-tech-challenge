package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import java.util.Optional;

import br.com.fiap.hospital.scheduling.adapter.presenter.view.CredentialView;

/**
 * O que a cadeia Basic precisa do núcleo: a credencial de um login. Ligada em
 * {@code CompositionConfig} a {@code AuthController::credentialOf}, para que a segurança não
 * conheça casos de uso nem persistência (research R1).
 */
@FunctionalInterface
public interface ICredentialReader {

    Optional<CredentialView> credentialOf(String login);
}
