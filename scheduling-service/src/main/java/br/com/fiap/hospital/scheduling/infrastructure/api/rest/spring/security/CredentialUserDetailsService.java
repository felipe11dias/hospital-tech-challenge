package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import java.util.Objects;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * O {@link UserDetailsService} da cadeia Basic: só chama a porta {@link ICredentialReader}
 * (research R1). Login inexistente vira {@link UsernameNotFoundException}, que o
 * {@code DaoAuthenticationProvider} esconde atrás da mesma falha da senha errada (F1 FR-009).
 */
final class CredentialUserDetailsService implements UserDetailsService {

    private final ICredentialReader credentials;

    CredentialUserDetailsService(ICredentialReader credentials) {
        this.credentials = Objects.requireNonNull(credentials, "Leitor de credenciais inválido");
    }

    @Override
    public UserDetails loadUserByUsername(String login) {
        return credentials.credentialOf(login)
                .map(credential -> User.withUsername(credential.login())
                        .password(credential.passwordHash())
                        .authorities(credential.authority())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Login inexistente."));
    }
}
