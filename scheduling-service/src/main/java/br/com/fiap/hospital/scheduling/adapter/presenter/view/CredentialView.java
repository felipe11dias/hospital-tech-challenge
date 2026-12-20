package br.com.fiap.hospital.scheduling.adapter.presenter.view;

/**
 * A credencial no formato que a cadeia Basic usa: a {@code authority} vem com o prefixo
 * ({@code ROLE_DOCTOR}).
 *
 * @param login     login
 * @param passwordHash hash BCrypt da senha
 * @param authority perfil com o prefixo {@code ROLE_}
 */
public record CredentialView(String login, String passwordHash, String authority) {

    @Override
    public String toString() {
        return "CredentialView[login=" + login + ", authority=" + authority + "]";
    }
}
