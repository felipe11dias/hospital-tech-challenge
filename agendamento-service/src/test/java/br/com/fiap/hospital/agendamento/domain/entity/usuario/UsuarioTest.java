package br.com.fiap.hospital.agendamento.domain.entity.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.agendamento.domain.exception.DadosInconsistentesException;

/** Invariantes do usuário, sem Spring (F1 FR-001, FR-013). */
class UsuarioTest {

    private static final UUID ID = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    private static final UUID MEDICO = UUID.fromString("b1000000-0000-4000-8000-000000000001");
    private static final UUID PACIENTE = UUID.fromString("a1000000-0000-4000-8000-000000000001");
    private static final String HASH = "$2a$10$hash";

    @Test
    void reconstituiUsuarioValido() {
        Usuario usuario = Usuario.reconstituir(ID, "dr.house", HASH, Perfil.MEDICO, null, MEDICO, null);

        assertThat(usuario.id()).isEqualTo(ID);
        assertThat(usuario.login()).isEqualTo("dr.house");
        assertThat(usuario.senhaHash()).isEqualTo(HASH);
        assertThat(usuario.perfil()).isEqualTo(Perfil.MEDICO);
        assertThat(usuario.medicoId()).contains(MEDICO);
        assertThat(usuario.pacienteId()).isEmpty();
        assertThat(usuario.enfermeiroId()).isEmpty();
    }

    @Test
    void recusaLoginVazio() {
        assertThatThrownBy(() -> Usuario.reconstituir(ID, " ", HASH, Perfil.MEDICO, null, MEDICO, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("login");
    }

    @Test
    void recusaLoginAcimaDeSessentaCaracteres() {
        String login = "a".repeat(Usuario.TAMANHO_MAXIMO_DO_LOGIN + 1);

        assertThatThrownBy(() -> Usuario.reconstituir(ID, login, HASH, Perfil.MEDICO, null, MEDICO, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60");
    }

    @Test
    void aceitaLoginComSessentaCaracteres() {
        String login = "a".repeat(Usuario.TAMANHO_MAXIMO_DO_LOGIN);

        assertThat(Usuario.reconstituir(ID, login, HASH, Perfil.MEDICO, null, MEDICO, null).login()).hasSize(60);
    }

    @Test
    void recusaPerfilAusente() {
        assertThatThrownBy(() -> Usuario.reconstituir(ID, "dr.house", HASH, null, null, MEDICO, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("perfil");
    }

    @Test
    void recusaHashAusente() {
        assertThatThrownBy(() -> Usuario.reconstituir(ID, "dr.house", "", Perfil.MEDICO, null, MEDICO, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hash");
    }

    @Test
    void recusaUsuarioSemCadastroDePessoa() {
        assertThatThrownBy(() -> Usuario.reconstituir(ID, "dr.house", HASH, Perfil.MEDICO, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exatamente um cadastro");
    }

    @Test
    void recusaUsuarioComDoisCadastrosDePessoa() {
        assertThatThrownBy(() -> Usuario.reconstituir(ID, "dr.house", HASH, Perfil.MEDICO, PACIENTE, MEDICO, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exatamente um cadastro");
    }

    @Test
    void identificacaoDePacienteDoPacienteEOSeuCadastro() {
        Usuario paciente = Usuario.reconstituir(ID, "paciente.maria", HASH, Perfil.PACIENTE, PACIENTE, null, null);

        assertThat(paciente.identificacaoDePaciente()).contains(PACIENTE);
    }

    @Test
    void identificacaoDePacienteDoMedicoEVazia() {
        assertThat(Usuario.reconstituir(ID, "dr.house", HASH, Perfil.MEDICO, null, MEDICO, null)
                .identificacaoDePaciente()).isEmpty();
    }

    @Test
    void identificacaoDePacienteDoEnfermeiroEVazia() {
        UUID enfermeiro = UUID.fromString("c1000000-0000-4000-8000-000000000001");

        assertThat(Usuario.reconstituir(ID, "enf.ana", HASH, Perfil.ENFERMEIRO, null, null, enfermeiro)
                .identificacaoDePaciente()).isEmpty();
    }

    @Test
    void pacienteSemCadastroDePacienteEDadoInconsistente() {
        Usuario inconsistente = Usuario.reconstituir(ID, "paciente.sem.cadastro", HASH, Perfil.PACIENTE, null, MEDICO, null);

        assertThatThrownBy(inconsistente::identificacaoDePaciente)
                .isInstanceOf(DadosInconsistentesException.class)
                .hasMessageContaining(ID.toString());
    }

    @Test
    void cadastroDoTipoDoPerfilPassaNaConferencia() {
        UUID enfermeiro = UUID.fromString("c1000000-0000-4000-8000-000000000001");

        Usuario.reconstituir(ID, "dr.house", HASH, Perfil.MEDICO, null, MEDICO, null).conferirCadastroDoPerfil();
        Usuario.reconstituir(ID, "enf.ana", HASH, Perfil.ENFERMEIRO, null, null, enfermeiro).conferirCadastroDoPerfil();
        Usuario.reconstituir(ID, "paciente.maria", HASH, Perfil.PACIENTE, PACIENTE, null, null).conferirCadastroDoPerfil();
    }

    @Test
    void medicoVinculadoAUmPacienteEDadoInconsistente() {
        Usuario inconsistente = Usuario.reconstituir(ID, "medico.errado", HASH, Perfil.MEDICO, PACIENTE, null, null);

        assertThatThrownBy(inconsistente::conferirCadastroDoPerfil)
                .isInstanceOf(DadosInconsistentesException.class)
                .hasMessageContaining("MEDICO");
    }

    @Test
    void enfermeiroVinculadoAUmMedicoEDadoInconsistente() {
        Usuario inconsistente = Usuario.reconstituir(ID, "enfermeiro.errado", HASH, Perfil.ENFERMEIRO, null, MEDICO, null);

        assertThatThrownBy(inconsistente::conferirCadastroDoPerfil).isInstanceOf(DadosInconsistentesException.class);
    }

    @Test
    void pacienteVinculadoAUmMedicoFalhaNaConferencia() {
        Usuario inconsistente = Usuario.reconstituir(ID, "paciente.errado", HASH, Perfil.PACIENTE, null, MEDICO, null);

        assertThatThrownBy(inconsistente::conferirCadastroDoPerfil).isInstanceOf(DadosInconsistentesException.class);
    }

    @Test
    void igualdadePelaIdentificacao() {
        Usuario um = Usuario.reconstituir(ID, "dr.house", HASH, Perfil.MEDICO, null, MEDICO, null);
        Usuario outro = Usuario.reconstituir(ID, "outro.login", HASH, Perfil.MEDICO, null, MEDICO, null);

        assertThat(um).isEqualTo(outro).hasSameHashCodeAs(outro);
        assertThat(um.toString()).doesNotContain(HASH);
    }
}
