package br.com.fiap.hospital.agendamento.infrastructure.persistence.jpa.usuario;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import br.com.fiap.hospital.agendamento.adapter.datasource.data.UsuarioData;
import br.com.fiap.hospital.agendamento.infrastructure.main.AgendamentoServiceApplication;
import br.com.fiap.hospital.agendamento.support.ChavesDeTeste;

/** Leitura por login contra a V1 real: o mapeamento valida, o perfil vem junto (data-model.md). */
@Testcontainers
@SpringBootTest(classes = AgendamentoServiceApplication.class, webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class UsuarioDataSourceJpaIT {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    @Autowired
    UsuarioDataSourceJpa usuarios;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        propriedades.add("spring.datasource.username", POSTGRES::getUsername);
        propriedades.add("spring.datasource.password", POSTGRES::getPassword);
        ChavesDeTeste.registrar(propriedades);
    }

    @Test
    void leOUsuarioComOPerfilGravado() {
        UsuarioData dados = usuarios.buscarPorLogin("dr.house").orElseThrow();

        assertThat(dados.id()).isEqualTo(UUID.fromString("d1000000-0000-4000-8000-000000000001"));
        assertThat(dados.login()).isEqualTo("dr.house");
        assertThat(dados.senhaHash()).startsWith("$2a$10$");
        assertThat(dados.perfil()).isEqualTo("ROLE_MEDICO");
        assertThat(dados.medicoId()).isEqualTo(UUID.fromString("b1000000-0000-4000-8000-000000000001"));
        assertThat(dados.pacienteId()).isNull();
        assertThat(dados.enfermeiroId()).isNull();
    }

    @Test
    void leOVinculoDoPaciente() {
        assertThat(usuarios.buscarPorLogin("paciente.maria")).hasValueSatisfying(dados -> {
            assertThat(dados.perfil()).isEqualTo("ROLE_PACIENTE");
            assertThat(dados.pacienteId()).isEqualTo(UUID.fromString("a1000000-0000-4000-8000-000000000001"));
        });
    }

    @Test
    void loginInexistenteDevolveVazio() {
        assertThat(usuarios.buscarPorLogin("fantasma")).isEmpty();
    }
}
