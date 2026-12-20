package br.com.fiap.hospital.scheduling.adapter.presenter;

import br.com.fiap.hospital.scheduling.adapter.presenter.view.CredentialView;
import br.com.fiap.hospital.scheduling.adapter.presenter.view.TokenView;
import br.com.fiap.hospital.scheduling.application.dto.CredentialDTO;
import br.com.fiap.hospital.scheduling.application.dto.IssuedTokenDTO;

/** Formata a saída dos casos de uso de autenticação para a borda HTTP (research R6, R9). */
public final class AuthPresenter {

    static final String PREFIX = "ROLE_";
    static final String TOKEN_TYPE = "Bearer";

    private AuthPresenter() {
    }

    public static CredentialView credential(CredentialDTO credential) {
        return new CredentialView(credential.login(), credential.passwordHash(), PREFIX + credential.role().name());
    }

    public static TokenView token(IssuedTokenDTO issued) {
        return new TokenView(issued.token(), TOKEN_TYPE, issued.expiresAt());
    }
}
