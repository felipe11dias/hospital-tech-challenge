package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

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
 * Basic conferido pelo {@code DaoAuthenticationProvider} sobre o {@link ICredencialReader} e o
 * {@link PasswordEncoder} (R1, R2). Qualquer falha de credencial tem uma resposta só (FR-009).
 *
 * <p>{@code @Order(2)}: tudo o mais exige um JWT válido, sem sessão e sem CSRF; só as rotas de
 * {@code hospital.seguranca.rotas-publicas} passam sem ele, e essa lista só é preenchida no perfil
 * {@code local} (R10). O {@link JwtDecoder} e o {@link PasswordEncoder} chegam pelo tipo, sem que
 * este pacote conheça os de token e de criptografia.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@EnableConfigurationProperties(SegurancaProperties.class)
public class SecurityConfig {

    public static final String ROTA_DO_TOKEN = "/api/v1/auth/token";
    static final String REALM = "agendamento";
    static final int ORDEM_DA_CADEIA_BASIC = 1;
    static final int ORDEM_DA_CADEIA_JWT = 2;

    @Bean
    @Order(ORDEM_DA_CADEIA_BASIC)
    SecurityFilterChain cadeiaBasic(HttpSecurity http, ICredencialReader credenciais, PasswordEncoder codificador)
            throws Exception {
        ProblemDetailAuthenticationEntryPoint credenciaisInvalidas = ProblemDetailAuthenticationEntryPoint.basic(REALM);
        DaoAuthenticationProvider provedor = new DaoAuthenticationProvider(new CredencialUserDetailsService(credenciais));
        provedor.setPasswordEncoder(codificador);

        http.securityMatcher(ROTA_DO_TOKEN)
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(HttpMethod.POST, ROTA_DO_TOKEN).authenticated()
                        // Outro método não tem handler: segue até o MVC, que responde 405 com
                        // Allow: POST. Negar aqui diria "acesso negado" a quem só errou o método.
                        .anyRequest().permitAll())
                .authenticationManager(new ProviderManager(provedor))
                .httpBasic(basic -> basic.realmName(REALM).authenticationEntryPoint(credenciaisInvalidas))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(credenciaisInvalidas)
                        .accessDeniedHandler(new ProblemDetailAccessDeniedHandler()))
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable);
        return http.build();
    }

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
