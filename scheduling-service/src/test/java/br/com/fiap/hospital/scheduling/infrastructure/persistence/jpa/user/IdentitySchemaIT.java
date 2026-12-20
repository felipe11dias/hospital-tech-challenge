package br.com.fiap.hospital.scheduling.infrastructure.persistence.jpa.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A migração V1 contra um PostgreSQL real: as garantias do modelo v1 que só o banco dá
 * (F1 FR-013, SC-003, FR-010). O perfil único (CA14) tem teste próprio, em {@code SingleRoleIT}.
 */
@Testcontainers
class IdentitySchemaIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final String AUDIT_COLUMNS = "now(), now(), 'teste', 'teste'";
    private static final String USER_COLUMNS =
            "(login, password_hash, patient_id, doctor_id, nurse_id, created_at, last_updated_at, created_by, last_updated_by)";
    private static final String HASH = "'$2a$10$abcdefghijklmnopqrstuuMZ9n2iP0yJ4mQe6bJkVbq0z2nHf3W6S'";
    private static final String DOCTOR_HOUSE = "'b1000000-0000-4000-8000-000000000001'";

    @BeforeAll
    static void migrate() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @Test
    void userWithoutPersonRecordIsRejected() {
        assertThatThrownBy(() -> execute("INSERT INTO user_account " + USER_COLUMNS
                + " VALUES ('sem.pessoa', " + HASH + ", NULL, NULL, NULL, " + AUDIT_COLUMNS + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_user_account_one_person");
    }

    @Test
    void userWithTwoPersonRecordsIsRejected() {
        assertThatThrownBy(() -> execute("INSERT INTO user_account " + USER_COLUMNS
                + " VALUES ('duas.pessoas', " + HASH + ", 'a1000000-0000-4000-8000-000000000001', "
                + DOCTOR_HOUSE + ", NULL, " + AUDIT_COLUMNS + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_user_account_one_person");
    }

    @Test
    void twoUsersCannotPointToTheSamePerson() {
        assertThatThrownBy(() -> execute("INSERT INTO user_account " + USER_COLUMNS
                + " VALUES ('outro.house', " + HASH + ", NULL, " + DOCTOR_HOUSE + ", NULL, " + AUDIT_COLUMNS + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_user_account_doctor");
    }

    @Test
    void roleOutsideDomainIsRejected() {
        assertThatThrownBy(() -> execute("INSERT INTO role (name, description, created_at, last_updated_at, created_by, last_updated_by)"
                + " VALUES ('ROLE_ADMIN', 'fora do dominio', " + AUDIT_COLUMNS + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_role_name");
    }

    @Test
    void everyStoredPasswordHashIsBCrypt() throws SQLException {
        List<String> hashes = query("SELECT password_hash FROM user_account");

        assertThat(hashes).isNotEmpty().allMatch(hash -> hash.matches("^\\$2[ab]\\$10\\$.{53}$"));
    }

    @Test
    void demoSeedHasOneUserPerRole() throws SQLException {
        List<String> users = query("""
                SELECT u.login || ' ' || p.name
                  FROM user_account u
                  JOIN user_role up ON up.user_id = u.id
                  JOIN role p ON p.id = up.role_id
                 ORDER BY u.login""");

        assertThat(users).containsExactly(
                "dr.house ROLE_DOCTOR", "enf.ana ROLE_NURSE", "paciente.maria ROLE_PATIENT");
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static List<String> query(String sql) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                rows.add(result.getString(1));
            }
        }
        return rows;
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
