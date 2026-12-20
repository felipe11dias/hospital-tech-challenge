package br.com.fiap.hospital.history;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Sem a chave pública, o histórico não sobe, em vez de recusar todo token sem dizer por quê
 * (edge case da F1; research R3). O banco existe, para que a falha seja a da chave.
 */
@Testcontainers
class ContextWithoutPublicKeyIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @TempDir
    Path folder;

    @Test
    void doesNotStartWithMissingKeyFile() {
        assertThatThrownBy(() -> start(folder.resolve("public.pem").toUri().toString()))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Chave pública do JWT não encontrada");
    }

    @Test
    void doesNotStartWithFolderInPlaceOfKey() throws Exception {
        // O que o Docker Desktop no Windows monta quando o arquivo da chave não existe no host.
        Path folderInPlace = Files.createDirectory(folder.resolve("public.pem"));

        assertThatThrownBy(() -> start(folderInPlace.toUri().toString()))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Chave pública do JWT não encontrada");
    }

    @Test
    void doesNotStartWithMalformedContent() throws Exception {
        Path invalid = Files.writeString(folder.resolve("invalida.pem"), "isto não é uma chave");

        assertThatThrownBy(() -> start(invalid.toUri().toString()))
                .hasStackTraceContaining("não é uma chave RSA no formato X.509");
    }

    private static void start(String publicKey) {
        // Argumentos de linha de comando, e não properties(): estas são padrões, e o
        // application.yml as sobrescreveria.
        new SpringApplicationBuilder(HistoryServiceApplication.class)
                .run("--server.port=0",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--hospital.jwt.public-key=" + publicKey)
                .close();
    }
}
