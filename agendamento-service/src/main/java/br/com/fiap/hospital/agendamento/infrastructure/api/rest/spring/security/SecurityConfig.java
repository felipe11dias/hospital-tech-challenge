package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * As cadeias de filtros do agendamento (ADR-007; research R8).
 *
 * <p>{@code @Order(2)}: tudo o que não é a rota do token exige um JWT válido, sem sessão e sem
 * CSRF; só as rotas de {@code hospital.seguranca.rotas-publicas} passam sem ele, e essa lista só
 * é preenchida no perfil {@code local} (R10). A cadeia Basic da rota do token, {@code @Order(1)},
 * entra com a US1. O {@link JwtDecoder} chega pelo tipo, sem que este pacote conheça o de token.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(SegurancaProperties.class)
public class SecurityConfig {

    static final int ORDEM_DA_CADEIA_JWT = 2;

    @Bean
    @Order(ORDEM_DA_CADEIA_JWT)
    SecurityFilterChain cadeiaJwt(HttpSecurity http, JwtDecoder decodificador, SegurancaProperties seguranca)
            throws Exception {
        ProblemDetailAuthenticationEntryPoint naoAutenticado = ProblemDetailAuthenticationEntryPoint.bearer();
        ProblemDetailAccessDeniedHandler acessoNegado = new ProblemDetailAccessDeniedHandler();

        http.authorizeHttpRequests(rotas -> {
                    if (!seguranca.rotasPublicas().isEmpty()) {
                        rotas.requestMatchers(seguranca.rotasPublicas().toArray(String[]::new)).permitAll();
                    }
                    rotas.anyRequest().authenticated();
                })
                .oauth2ResourceServer(servidor -> servidor
                        .jwt(jwt -> jwt.decoder(decodificador).jwtAuthenticationConverter(conversorDeAutenticacao()))
                        .authenticationEntryPoint(naoAutenticado)
                        .accessDeniedHandler(acessoNegado))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(naoAutenticado)
                        .accessDeniedHandler(acessoNegado))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable);
        return http.build();
    }

    private static JwtAuthenticationConverter conversorDeAutenticacao() {
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(new RolesClaimAuthoritiesConverter());
        return conversor;
    }
}
