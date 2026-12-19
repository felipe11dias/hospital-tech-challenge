package br.com.fiap.hospital.agendamento.adapter.presenter;

import br.com.fiap.hospital.agendamento.application.dto.CredencialDTO;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;

/** Expõe aos testes de outros pacotes a authority que o presenter entrega à cadeia Basic. */
public final class AuthPresenterAcesso {

    private AuthPresenterAcesso() {
    }

    public static String authorityDe(Perfil perfil) {
        return AuthPresenter.credencial(new CredencialDTO("qualquer", "hash", perfil)).authority();
    }
}
