package br.com.fiap.hospital.agendamento.adapter.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.agendamento.adapter.datasource.data.UsuarioData;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/** Banco → domínio: o prefixo {@code ROLE_} sai na leitura (research R9). */
class UsuarioGatewayTest {

    private static final UUID ID = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    private static final UUID MEDICO = UUID.fromString("b1000000-0000-4000-8000-000000000001");

    @ParameterizedTest
    @CsvSource({"ROLE_MEDICO, MEDICO", "ROLE_ENFERMEIRO, ENFERMEIRO", "ROLE_PACIENTE, PACIENTE"})
    void tiraOPrefixoDoPerfilGravado(String gravado, Perfil esperado) {
        assertThat(UsuarioGateway.perfilDe(gravado)).isEqualTo(esperado);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"MEDICO", "ROLE_ADMIN", "role_medico"})
    void recusaPerfilGravadoForaDoPadrao(String gravado) {
        assertThatThrownBy(() -> UsuarioGateway.perfilDe(gravado)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reconstituiOUsuarioComOsVinculos() {
        UsuarioData dados = new UsuarioData(ID, "dr.house", "$2a$10$hash", "ROLE_MEDICO", null, MEDICO, null);

        Optional<Usuario> usuario = UsuarioGateway.create(login -> Optional.of(dados)).buscarPorLogin("dr.house");

        assertThat(usuario).hasValueSatisfying(u -> {
            assertThat(u.id()).isEqualTo(ID);
            assertThat(u.perfil()).isEqualTo(Perfil.MEDICO);
            assertThat(u.medicoId()).contains(MEDICO);
        });
    }

    @Test
    void loginInexistenteDevolveVazio() {
        assertThat(UsuarioGateway.create(login -> Optional.empty()).buscarPorLogin("fantasma")).isEmpty();
    }
}
