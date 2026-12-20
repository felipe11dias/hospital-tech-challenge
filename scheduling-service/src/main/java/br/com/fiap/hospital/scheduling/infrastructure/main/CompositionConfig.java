package br.com.fiap.hospital.scheduling.infrastructure.main;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.fiap.hospital.scheduling.adapter.controller.AuthController;
import br.com.fiap.hospital.scheduling.adapter.datasource.IUserDataSource;
import br.com.fiap.hospital.scheduling.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security.ICredentialReader;

/**
 * Ponto único de composição (Martin, Clean Architecture, cap. 26 — o componente Main).
 *
 * <p>Os casos de uso, gateways e controllers de adaptação não têm anotação de framework: é aqui
 * que eles ganham as suas dependências. As implementações das fronteiras (origens de dados,
 * codificador do token) chegam pelo tipo, de cada módulo da infraestrutura.
 */
@Configuration(proxyBeanMethods = false)
public class CompositionConfig {

    /** Relógio do serviço, em UTC (research R4). */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    AuthController authController(IUserDataSource users, ITokenEncoder encoder, Clock clock) {
        return AuthController.create(users, encoder, clock);
    }

    /** A porta da cadeia Basic, ligada ao controller de adaptação (research R1). */
    @Bean
    ICredentialReader credentialReader(AuthController auth) {
        return auth::credentialOf;
    }
}
