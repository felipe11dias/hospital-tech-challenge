package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lê o claim {@code roles} e recoloca o prefixo {@code ROLE_}: {@code ["MEDICO"]} vira a authority
 * {@code ROLE_MEDICO}, que é o que {@code hasRole('MEDICO')} confere (ADR-007; research R9).
 *
 * <p>Sem o claim, ou com ele vazio, o token autentica sem nenhuma authority: nenhum
 * {@code @PreAuthorize} passa, e a resposta é 403.
 */
public final class RolesClaimAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    static final String CLAIM = "roles";
    static final String PREFIXO = "ROLE_";

    @Override
    public Collection<GrantedAuthority> convert(Jwt token) {
        List<String> perfis = token.getClaimAsStringList(CLAIM);
        if (perfis == null) {
            return List.of();
        }
        return perfis.stream()
                .filter(Objects::nonNull)
                .map(String::strip)
                .filter(perfil -> !perfil.isEmpty())
                .<GrantedAuthority>map(perfil -> new SimpleGrantedAuthority(PREFIXO + perfil))
                .toList();
    }
}
