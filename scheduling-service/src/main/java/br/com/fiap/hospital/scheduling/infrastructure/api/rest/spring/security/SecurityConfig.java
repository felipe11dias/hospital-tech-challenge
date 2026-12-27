package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * As cadeias de filtros do agendamento (ADR-007; research R8).
 *
 * <p>{@code @Order(1)}: a única rota que aceita senha, {@code POST /api/v1/auth/token}, com HTTP
 * Basic conferido pelo {@code DaoAuthenticationProvider} sobre o {@link ICredentialReader} e o
 * {@link PasswordEncoder} (R1, R2). Qualquer falha de credencial tem uma resposta só (FR-009).
 *
 * <p>{@code @Order(2)}: tudo o mais exige um JWT válido, sem sessão e sem CSRF; só as rotas de
 * {@code hospital.security.public-routes} passam sem ele, e essa lista só é preenchida no perfil
 * {@code local} (R10). O {@link JwtDecoder} e o {@link PasswordEncoder} chegam pelo tipo, sem que
 * este pacote conheça os de token e de criptografia.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(HospitalSecurityProperties.class)
public class SecurityConfig {

    public static final String TOKEN_ROUTE = "/api/v1/auth/token";
    static final String REALM = "scheduling";
    static final int BASIC_CHAIN_ORDER = 1;
    static final int JWT_CHAIN_ORDER = 2;

    @Bean
    @Order(BASIC_CHAIN_ORDER)
    SecurityFilterChain basicChain(HttpSecurity http, ICredentialReader credentials, PasswordEncoder encoder)
            throws Exception {
        ProblemDetailAuthenticationEntryPoint invalidCredentials = ProblemDetailAuthenticationEntryPoint.basic(REALM);
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(new CredentialUserDetailsService(credentials));
        provider.setPasswordEncoder(encoder);

        http.securityMatcher(TOKEN_ROUTE)
                .authorizeHttpRequests(routes -> routes
                        .requestMatchers(HttpMethod.POST, TOKEN_ROUTE).authenticated()
                        // Outro método não tem handler: segue até o MVC, que responde 405 com
                        // Allow: POST. Negar aqui diria "acesso negado" a quem só errou o método.
                        .anyRequest().permitAll())
                .authenticationManager(new ProviderManager(provider))
                .httpBasic(basic -> basic.realmName(REALM).authenticationEntryPoint(invalidCredentials))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(invalidCredentials)
                        .accessDeniedHandler(new ProblemDetailAccessDeniedHandler()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable);
        return http.build();
    }

    @Bean
    @Order(JWT_CHAIN_ORDER)
    SecurityFilterChain jwtChain(HttpSecurity http, JwtDecoder decoder, HospitalSecurityProperties security)
            throws Exception {
        ProblemDetailAuthenticationEntryPoint unauthenticated = ProblemDetailAuthenticationEntryPoint.bearer();
        ProblemDetailAccessDeniedHandler accessDenied = new ProblemDetailAccessDeniedHandler();

        http.authorizeHttpRequests(routes -> {
                    if (!security.publicRoutes().isEmpty()) {
                        routes.requestMatchers(security.publicRoutes().toArray(String[]::new)).permitAll();
                    }
                    routes.anyRequest().authenticated();
                })
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(authenticationConverter()))
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(accessDenied))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(accessDenied))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable);
        return http.build();
    }

    private static JwtAuthenticationConverter authenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new RolesClaimAuthoritiesConverter());
        return converter;
    }
}
