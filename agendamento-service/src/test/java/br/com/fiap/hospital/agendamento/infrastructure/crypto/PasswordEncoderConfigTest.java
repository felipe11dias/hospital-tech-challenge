package br.com.fiap.hospital.agendamento.infrastructure.crypto;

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

    private final PasswordEncoder codificador = new PasswordEncoderConfig().passwordEncoder();

    @Test
    void conferirASenhaDeDemonstracaoContraOHashDaMigracao() throws IOException {
        String hash = hashDaMigracao("dr.house");

        assertThat(hash).startsWith("$2a$10$");
        assertThat(codificador.matches("Senha@Medico1", hash)).isTrue();
        assertThat(codificador.matches("senha-errada", hash)).isFalse();
    }

    @Test
    void gerarHashBCryptDeCustoDez() {
        assertThat(codificador.encode("Senha@Medico1")).startsWith("$2a$10$");
    }

    @Test
    void recusarSenhaAcimaDeSetentaEDoisBytes() {
        String senha = "x".repeat(73);

        assertThatThrownBy(() -> codificador.encode(senha))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("72 bytes");
    }

    @Test
    void aceitarSenhaDeAteSetentaEDoisBytes() {
        // A recusa é na codificação: como nenhum hash de senha longa chega a existir, a conferência
        // não precisa repeti-la (o BCrypt do Spring Security 7.2 só olha os 72 primeiros bytes).
        assertThat(codificador.matches("x".repeat(72), codificador.encode("x".repeat(72)))).isTrue();
    }

    private static String hashDaMigracao(String login) throws IOException {
        try (InputStream migracao = PasswordEncoderConfigTest.class
                .getResourceAsStream("/db/migration/V1__identidade_e_cadastros.sql")) {
            String sql = new String(migracao.readAllBytes(), StandardCharsets.UTF_8);
            Matcher hash = Pattern.compile("'" + Pattern.quote(login) + "',\\s*'(\\$2a\\$[^']+)'").matcher(sql);
            assertThat(hash.find()).as("hash de %s na V1", login).isTrue();
            return hash.group(1);
        }
    }
}
