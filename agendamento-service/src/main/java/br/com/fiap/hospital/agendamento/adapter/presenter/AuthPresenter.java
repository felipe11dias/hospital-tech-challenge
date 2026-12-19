package br.com.fiap.hospital.agendamento.adapter.presenter;

import br.com.fiap.hospital.agendamento.adapter.presenter.view.CredencialView;
import br.com.fiap.hospital.agendamento.adapter.presenter.view.TokenView;
import br.com.fiap.hospital.agendamento.application.dto.CredencialDTO;
import br.com.fiap.hospital.agendamento.application.dto.TokenEmitidoDTO;

/** Formata a saída dos casos de uso de autenticação para a borda HTTP (research R6, R9). */
public final class AuthPresenter {

    static final String PREFIXO = "ROLE_";
    static final String TIPO_DO_TOKEN = "Bearer";

    private AuthPresenter() {
    }

    public static CredencialView credencial(CredencialDTO credencial) {
        return new CredencialView(credencial.login(), credencial.senhaHash(), PREFIXO + credencial.perfil().name());
    }

    public static TokenView token(TokenEmitidoDTO emitido) {
        return new TokenView(emitido.token(), TIPO_DO_TOKEN, emitido.expiraEm());
    }
}
