package br.com.fiap.hospital.historico.security;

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
 * {@code iss} igual a {@value #EMISSOR}. As authorities vêm do claim {@code roles} com o prefixo
 * {@code ROLE_} recolocado. Tudo exige token, menos as rotas de
 * {@code hospital.seguranca.rotas-publicas}, preenchidas só no perfil {@code local} (R10).
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(SegurancaProperties.class)
public class SecurityConfig {

    /** Claim {@code iss} do token emitido pelo agendamento. */
    public static final String EMISSOR = "agendamento-service";

    @Bean
    JwtDecoder jwtDecoder(@Value("${hospital.jwt.chave-publica}") Resource chavePublica) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withPublicKey(ChavePublicaRsa.carregar(chavePublica)).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISSOR));
        return decodificador;
    }

    @Bean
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
