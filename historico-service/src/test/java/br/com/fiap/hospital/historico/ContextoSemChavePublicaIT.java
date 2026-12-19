package br.com.fiap.hospital.historico;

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
class ContextoSemChavePublicaIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @TempDir
    Path pasta;

    @Test
    void naoSobeComOArquivoDaChaveAusente() {
        assertThatThrownBy(() -> subir(pasta.resolve("public.pem").toUri().toString()))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Chave pública do JWT não encontrada");
    }

    @Test
    void naoSobeComUmaPastaNoLugarDaChave() throws Exception {
        // O que o Docker Desktop no Windows monta quando o arquivo da chave não existe no host.
        Path pastaNoLugar = Files.createDirectory(pasta.resolve("public.pem"));

        assertThatThrownBy(() -> subir(pastaNoLugar.toUri().toString()))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Chave pública do JWT não encontrada");
    }

    @Test
    void naoSobeComConteudoForaDoFormato() throws Exception {
        Path invalida = Files.writeString(pasta.resolve("invalida.pem"), "isto não é uma chave");

        assertThatThrownBy(() -> subir(invalida.toUri().toString()))
                .hasStackTraceContaining("não é uma chave RSA no formato X.509");
    }

    private static void subir(String chavePublica) {
        // Argumentos de linha de comando, e não properties(): estas são padrões, e o
        // application.yml as sobrescreveria.
        new SpringApplicationBuilder(HistoricoServiceApplication.class)
                .run("--server.port=0",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--hospital.jwt.chave-publica=" + chavePublica)
                .close();
    }
}
