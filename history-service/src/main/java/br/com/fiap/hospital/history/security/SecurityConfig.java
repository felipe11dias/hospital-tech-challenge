package br.com.fiap.hospital.history.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * O histórico só verifica: Resource Server com a chave pública, sem cadastro de usuários, sem
 * senha e sem sessão (ADR-007; F1 FR-011, CA10; research R12).
 *
 * <p>O token só é aceito com assinatura que confere, {@code exp} no futuro (tolerância de 60 s) e
 * {@code iss} igual a {@value #ISSUER}. As authorities vêm do claim {@code roles} com o prefixo
 * {@code ROLE_} recolocado. Tudo exige token, menos as rotas de
 * {@code hospital.security.public-routes}, preenchidas só no perfil {@code local} (R10).
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(HospitalSecurityProperties.class)
public class SecurityConfig {

    /** Claim {@code iss} do token emitido pelo agendamento. */
    public static final String ISSUER = "scheduling-service";

    @Bean
    JwtDecoder jwtDecoder(@Value("${hospital.jwt.public-key}") Resource keyFile) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(RsaPublicKeyLoader.load(keyFile)).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    @Bean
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
