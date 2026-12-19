package br.com.fiap.hospital.agendamento.infrastructure.main;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.com.fiap.hospital.agendamento.adapter.controller.AuthController;
import br.com.fiap.hospital.agendamento.adapter.datasource.IUsuarioDataSource;
import br.com.fiap.hospital.agendamento.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security.ICredencialReader;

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
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    AuthController authController(IUsuarioDataSource usuarios, ITokenEncoder codificador, Clock relogio) {
        return AuthController.create(usuarios, codificador, relogio);
    }

    /** A porta da cadeia Basic, ligada ao controller de adaptação (research R1). */
    @Bean
    ICredencialReader credencialReader(AuthController auth) {
        return auth::credencialDe;
    }
}
