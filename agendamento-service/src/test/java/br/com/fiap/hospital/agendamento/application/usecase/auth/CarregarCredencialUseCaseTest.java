package br.com.fiap.hospital.agendamento.application.usecase.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.agendamento.application.dto.CredencialDTO;
import br.com.fiap.hospital.agendamento.application.gateway.IUsuarioGateway;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;

/** A credencial entregue à autenticação (research R1). */
class CarregarCredencialUseCaseTest {

    private final IUsuarioGateway usuarios =
            login -> "dr.house".equals(login) ? Optional.of(UsuariosDeTeste.DR_HOUSE) : Optional.empty();

    @Test
    void entregaLoginHashEPerfil() {
        assertThat(CarregarCredencialUseCase.create(usuarios).run("dr.house"))
                .contains(new CredencialDTO("dr.house", "$2a$10$hash", Perfil.MEDICO));
    }

    @Test
    void loginInexistenteDevolveVazio() {
        assertThat(CarregarCredencialUseCase.create(usuarios).run("fantasma")).isEmpty();
    }

    @Test
    void loginEmBrancoDevolveVazioSemConsultar() {
        IUsuarioGateway falha = login -> {
            throw new AssertionError("não deveria consultar");
        };

        assertThat(CarregarCredencialUseCase.create(falha).run(" ")).isEmpty();
        assertThat(CarregarCredencialUseCase.create(falha).run(null)).isEmpty();
    }

    @Test
    void naoExpoeOHashNoToString() {
        assertThat(new CredencialDTO("dr.house", "$2a$10$hash", Perfil.MEDICO).toString()).doesNotContain("$2a$");
    }
}
