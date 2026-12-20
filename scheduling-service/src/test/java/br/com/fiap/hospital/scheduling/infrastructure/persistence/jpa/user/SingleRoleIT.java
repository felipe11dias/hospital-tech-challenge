package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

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
 * uk_user_role_user da V1; ADR-013; F1 CA14).
 */
@Testcontainers
class SingleRoleIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @BeforeAll
    static void migrate() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @Test
    void F1_CA14_databaseRejectsSecondRoleForSameUser() throws SQLException {
        assertThatThrownBy(() -> execute("""
                INSERT INTO user_role (user_id, role_id)
                SELECT u.id, p.id FROM user_account u, role p
                 WHERE u.login = 'dr.house' AND p.name = 'ROLE_NURSE'"""))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_user_role_user");

        assertThat(rolesOf("dr.house")).isEqualTo(1);
    }

    private static int rolesOf(String login) throws SQLException {
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT count(*) FROM user_role up JOIN user_account u ON u.id = up.user_id WHERE u.login = '"
                             + login + "'")) {
            result.next();
            return result.getInt(1);
        }
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
