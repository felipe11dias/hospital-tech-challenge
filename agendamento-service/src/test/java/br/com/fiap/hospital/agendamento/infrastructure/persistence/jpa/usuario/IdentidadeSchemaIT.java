package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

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
 * (F1 FR-013, SC-003, FR-010). O perfil único (CA14) tem teste próprio, em {@code PerfilUnicoIT}.
 */
@Testcontainers
class IdentidadeSchemaIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static final String AUDITORIA = "now(), now(), 'teste', 'teste'";
    private static final String COLUNAS_USUARIO =
            "(login, senha_hash, paciente_id, medico_id, enfermeiro_id, created_at, last_updated_at, created_by, last_updated_by)";
    private static final String HASH = "'$2a$10$abcdefghijklmnopqrstuuMZ9n2iP0yJ4mQe6bJkVbq0z2nHf3W6S'";
    private static final String MEDICO_HOUSE = "'b1000000-0000-4000-8000-000000000001'";

    @BeforeAll
    static void migrar() {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    @Test
    void usuarioSemCadastroDePessoaERecusado() {
        assertThatThrownBy(() -> executar("INSERT INTO usuario " + COLUNAS_USUARIO
                + " VALUES ('sem.pessoa', " + HASH + ", NULL, NULL, NULL, " + AUDITORIA + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_usuario_uma_pessoa");
    }

    @Test
    void usuarioComDoisCadastrosDePessoaERecusado() {
        assertThatThrownBy(() -> executar("INSERT INTO usuario " + COLUNAS_USUARIO
                + " VALUES ('duas.pessoas', " + HASH + ", 'a1000000-0000-4000-8000-000000000001', "
                + MEDICO_HOUSE + ", NULL, " + AUDITORIA + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_usuario_uma_pessoa");
    }

    @Test
    void doisUsuariosNaoApontamParaOMesmoCadastro() {
        assertThatThrownBy(() -> executar("INSERT INTO usuario " + COLUNAS_USUARIO
                + " VALUES ('outro.house', " + HASH + ", NULL, " + MEDICO_HOUSE + ", NULL, " + AUDITORIA + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("uk_usuario_medico");
    }

    @Test
    void perfilForaDoDominioERecusado() {
        assertThatThrownBy(() -> executar("INSERT INTO perfil (nome, descricao, created_at, last_updated_at, created_by, last_updated_by)"
                + " VALUES ('ROLE_ADMIN', 'fora do dominio', " + AUDITORIA + ")"))
                .isInstanceOf(SQLException.class)
                .hasMessageContaining("ck_perfil_nome");
    }

    @Test
    void todoHashDeSenhaGravadoEBCrypt() throws SQLException {
        List<String> hashes = consultar("SELECT senha_hash FROM usuario");

        assertThat(hashes).isNotEmpty().allMatch(hash -> hash.matches("^\\$2[ab]\\$10\\$.{53}$"));
    }

    @Test
    void cargaDeDemonstracaoTemUmUsuarioPorPerfil() throws SQLException {
        List<String> usuarios = consultar("""
                SELECT u.login || ' ' || p.nome
                  FROM usuario u
                  JOIN usuario_perfil up ON up.usuario_id = u.id
                  JOIN perfil p ON p.id = up.perfil_id
                 ORDER BY u.login""");

        assertThat(usuarios).containsExactly(
                "dr.house ROLE_MEDICO", "enf.ana ROLE_ENFERMEIRO", "paciente.maria ROLE_PACIENTE");
    }

    private static void executar(String sql) throws SQLException {
        try (Connection conexao = conectar(); Statement comando = conexao.createStatement()) {
            comando.executeUpdate(sql);
        }
    }

    private static List<String> consultar(String sql) throws SQLException {
        List<String> linhas = new ArrayList<>();
        try (Connection conexao = conectar();
             Statement comando = conexao.createStatement();
             ResultSet resultado = comando.executeQuery(sql)) {
            while (resultado.next()) {
                linhas.add(resultado.getString(1));
            }
        }
        return linhas;
    }

    private static Connection conectar() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
