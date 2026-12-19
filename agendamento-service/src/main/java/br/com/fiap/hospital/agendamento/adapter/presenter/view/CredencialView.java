package br.com.fiap.hospital.agendamento.adapter.presenter.view;

/**
 * A credencial no formato que a cadeia Basic usa: a {@code authority} vem com o prefixo
 * ({@code ROLE_MEDICO}).
 *
 * @param login     login
 * @param senhaHash hash BCrypt da senha
 * @param authority perfil com o prefixo {@code ROLE_}
 */
public record CredencialView(String login, String senhaHash, String authority) {

    @Override
    public String toString() {
        return "CredencialView[login=" + login + ", authority=" + authority + "]";
    }
}
