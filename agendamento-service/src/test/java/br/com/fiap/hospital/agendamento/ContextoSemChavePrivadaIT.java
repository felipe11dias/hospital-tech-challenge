package br.com.fiap.hospital.agendamento;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.agendamento.infrastructure.main.AgendamentoServiceApplication;

/**
 * Sem a chave privada, o agendamento não sobe, em vez de emitir tokens que ninguém consegue
 * verificar (edge case da F1; research R3). O banco existe, para que a falha seja a da chave.
 */
@Testcontainers
class ContextoSemChavePrivadaIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @TempDir
    Path pasta;

    @Test
    void naoSobeComOArquivoDaChaveAusente() {
        assertThatThrownBy(() -> subir(pasta.resolve("private.pem").toUri().toString()))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Chave privada do JWT não encontrada");
    }

    @Test
    void naoSobeComUmaPastaNoLugarDaChave() throws Exception {
        // O que o Docker Desktop no Windows monta quando o arquivo da chave não existe no host.
        Path pastaNoLugar = Files.createDirectory(pasta.resolve("private.pem"));

        assertThatThrownBy(() -> subir(pastaNoLugar.toUri().toString()))
                .rootCause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Chave privada do JWT não encontrada");
    }

    private static void subir(String chavePrivada) {
        // Argumentos de linha de comando, e não properties(): estas são padrões, e o
        // application.yml as sobrescreveria.
        new SpringApplicationBuilder(AgendamentoServiceApplication.class)
                .run("--server.port=0",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--hospital.jwt.chave-privada=" + chavePrivada)
                .close();
    }
}
