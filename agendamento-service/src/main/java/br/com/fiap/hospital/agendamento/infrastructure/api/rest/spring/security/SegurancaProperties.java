package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code hospital.seguranca}: as rotas liberadas sem token. Vazia no {@code application.yml} e
 * preenchida só no perfil {@code local} com o Actuator e o Swagger UI (constituição, Princípio III;
 * research R10).
 *
 * @param rotasPublicas padrões de caminho (sintaxe do {@code PathPattern}) liberados sem token
 */
@ConfigurationProperties("hospital.seguranca")
public record SegurancaProperties(List<String> rotasPublicas) {

    public SegurancaProperties {
        rotasPublicas = rotasPublicas == null ? List.of() : List.copyOf(rotasPublicas);
    }
}
