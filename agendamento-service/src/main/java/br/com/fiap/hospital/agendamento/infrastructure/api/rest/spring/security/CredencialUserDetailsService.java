package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import java.util.Objects;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * O {@link UserDetailsService} da cadeia Basic: só chama a porta {@link ICredencialReader}
 * (research R1). Login inexistente vira {@link UsernameNotFoundException}, que o
 * {@code DaoAuthenticationProvider} esconde atrás da mesma falha da senha errada (F1 FR-009).
 */
final class CredencialUserDetailsService implements UserDetailsService {

    private final ICredencialReader credenciais;

    CredencialUserDetailsService(ICredencialReader credenciais) {
        this.credenciais = Objects.requireNonNull(credenciais, "Leitor de credenciais inválido");
    }

    @Override
    public UserDetails loadUserByUsername(String login) {
        return credenciais.credencialDe(login)
                .map(credencial -> User.withUsername(credencial.login())
                        .password(credencial.senhaHash())
                        .authorities(credencial.authority())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Login inexistente."));
    }
}
