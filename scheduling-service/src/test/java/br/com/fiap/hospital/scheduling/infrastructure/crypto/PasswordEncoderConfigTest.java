package br.com.fiap.hospital.scheduling.infrastructure.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/** O codificador de senhas contra a carga da V1 e o limite do BCrypt (F1 FR-002, edge case de 72 bytes). */
class PasswordEncoderConfigTest {

    private final PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();

    @Test
    void demoPasswordMatchesTheMigrationHash() throws IOException {
        String hash = migrationHash("dr.house");

        assertThat(hash).startsWith("$2a$10$");
        assertThat(encoder.matches("Senha@Medico1", hash)).isTrue();
        assertThat(encoder.matches("wrong-password", hash)).isFalse();
    }

    @Test
    void generatesBCryptHashWithCostTen() {
        assertThat(encoder.encode("Senha@Medico1")).startsWith("$2a$10$");
    }

    @Test
    void rejectsPasswordOverSeventyTwoBytes() {
        String password = "x".repeat(73);

        assertThatThrownBy(() -> encoder.encode(password))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("72 bytes");
    }

    @Test
    void acceptsPasswordUpToSeventyTwoBytes() {
        // A recusa é na codificação: como nenhum hash de senha longa chega a existir, a conferência
        // não precisa repeti-la (o BCrypt do Spring Security 7.2 só olha os 72 primeiros bytes).
        assertThat(encoder.matches("x".repeat(72), encoder.encode("x".repeat(72)))).isTrue();
    }

    private static String migrationHash(String login) throws IOException {
        try (InputStream migration = PasswordEncoderConfigTest.class
                .getResourceAsStream("/db/migration/V1__identity_and_people.sql")) {
            String sql = new String(migration.readAllBytes(), StandardCharsets.UTF_8);
            Matcher hash = Pattern.compile("'" + Pattern.quote(login) + "',\\s*'(\\$2a\\$[^']+)'").matcher(sql);
            assertThat(hash.find()).as("hash de %s na V1", login).isTrue();
            return hash.group(1);
        }
    }
}
