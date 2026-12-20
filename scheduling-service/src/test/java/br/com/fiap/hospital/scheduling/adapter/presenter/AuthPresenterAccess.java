package br.com.fiap.hospital.scheduling.adapter.presenter;

import br.com.fiap.hospital.scheduling.application.dto.CredentialDTO;
import br.com.fiap.hospital.scheduling.domain.entity.user.Role;

/** Expõe aos testes de outros pacotes a authority que o presenter entrega à cadeia Basic. */
public final class AuthPresenterAccess {

    private AuthPresenterAccess() {
    }

    public static String authorityOf(Role role) {
        return AuthPresenter.credential(new CredentialDTO("qualquer", "hash", role)).authority();
    }
}
