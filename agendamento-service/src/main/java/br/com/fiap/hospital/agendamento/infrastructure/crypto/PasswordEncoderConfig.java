package br.com.fiap.hospital.agendamento.infrastructure.crypto;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Codificador de senhas do serviço: BCrypt de custo 10 (F1 FR-002; constituição, Princípio III).
 *
 * <p>Quem compara a senha é o {@code DaoAuthenticationProvider} da cadeia Basic, que recebe este
 * bean pelo tipo, sem importar este pacote (specs/001-autenticacao/research.md, R2). Nenhum caso
 * de uso cifra senha na F1: os usuários nascem por migração.
 */
@Configuration(proxyBeanMethods = false)
public class PasswordEncoderConfig {

    static final int CUSTO = 10;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(CUSTO);
    }
}
