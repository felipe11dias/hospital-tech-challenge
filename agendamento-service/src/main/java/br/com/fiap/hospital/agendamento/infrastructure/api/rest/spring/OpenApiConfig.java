package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentação OpenAPI do agendamento, servida pelo springdoc só no perfil {@code local}
 * (research R10). Declara os dois esquemas de autenticação: {@code basic}, só para
 * {@code POST /api/v1/auth/token}, e {@code bearer}, o padrão de todas as outras operações.
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    static final String BASIC = "basic";
    static final String BEARER = "bearer";

    @Bean
    OpenAPI documentacaoDaApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("agendamento-service")
                        .version("v1")
                        .description("Agendamento de consultas, cadastros e emissão do token de acesso."))
                .components(new Components()
                        .addSecuritySchemes(BASIC, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("basic")
                                .description("Login e senha, só para obter o token."))
                        .addSecuritySchemes(BEARER, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Token emitido por POST /api/v1/auth/token, válido por 1 hora.")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
