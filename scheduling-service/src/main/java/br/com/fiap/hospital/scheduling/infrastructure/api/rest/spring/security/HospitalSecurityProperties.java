package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code hospital.security}: as rotas liberadas sem token. Vazia no {@code application.yml} e
 * preenchida só no perfil {@code local} com o Actuator e o Swagger UI (constituição, Princípio III;
 * research R10).
 *
 * @param publicRoutes padrões de caminho (sintaxe do {@code PathPattern}) liberados sem token
 */
@ConfigurationProperties("hospital.security")
public record HospitalSecurityProperties(List<String> publicRoutes) {

    public HospitalSecurityProperties {
        publicRoutes = publicRoutes == null ? List.of() : List.copyOf(publicRoutes);
    }
}
