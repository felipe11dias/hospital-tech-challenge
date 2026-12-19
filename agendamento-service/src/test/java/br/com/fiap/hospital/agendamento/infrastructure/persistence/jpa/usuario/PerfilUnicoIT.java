package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Perfil único por usuário, garantido pelo banco (data-model.md, UsuarioPerfil.usuarioId; índice
 * uk_usuario_perfil_usuario da V1; ADR-013; F1 CA14).
 */
@Testcontainers
class PerfilUnicoIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @BeforeAll
    static void migrar() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @Test
    void F1_CA14_bancoRecusaSegundoPerfilParaOMesmoUsuario() throws SQLException {
        assertThatThrownBy(() -> executar("""
                INSERT INTO usuario_perfil (usuario_id, perfil_id)
                SELECT u.id, p.id FROM usuario u, perfil p
                 WHERE u.login = 'dr.house' AND p.nome = 'ROLE_ENFERMEIRO'"""))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_usuario_perfil_usuario");

        assertThat(perfisDe("dr.house")).isEqualTo(1);
    }

    private static int perfisDe(String login) throws SQLException {
        try (Connection conexao = conectar();
             Statement comando = conexao.createStatement();
             ResultSet resultado = comando.executeQuery(
                     "SELECT count(*) FROM usuario_perfil up JOIN usuario u ON u.id = up.usuario_id WHERE u.login = '"
                             + login + "'")) {
            resultado.next();
            return resultado.getInt(1);
        }
    }

    private static void executar(String sql) throws SQLException {
        try (Connection conexao = conectar(); Statement comando = conexao.createStatement()) {
            comando.executeUpdate(sql);
        }
    }

    private static Connection conectar() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
