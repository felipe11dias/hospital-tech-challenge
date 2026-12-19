package br.com.fiap.hospital.agendamento.application.usecase.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.agendamento.application.dto.TokenEmitidoDTO;
import br.com.fiap.hospital.agendamento.application.gateway.ITokenGateway;
import br.com.fiap.hospital.agendamento.application.gateway.IUsuarioGateway;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;
import br.com.fiap.hospital.agendamento.domain.exception.DadosInconsistentesException;

/** Emissão do token sem Spring, com relógio fixo e gateways simulados (F1 CA1; research R4). */
class EmitirTokenUseCaseTest {

    private static final Instant AGORA = Instant.parse("2026-12-19T14:00:00.750Z");
    private final Clock relogio = Clock.fixed(AGORA, ZoneOffset.UTC);
    private final TokenGatewaySimulado tokens = new TokenGatewaySimulado();

    @Test
    void F1_CA1_validadeDoTokenEDeUmaHora() {
        TokenEmitidoDTO emitido = EmitirTokenUseCase.create(login -> Optional.of(UsuariosDeTeste.DR_HOUSE), tokens, relogio)
                .run("dr.house");

        Instant emitidoEm = Instant.parse("2026-12-19T14:00:00Z");
        assertThat(tokens.chamadas).containsExactly(new Chamada(UsuariosDeTeste.DR_HOUSE, emitidoEm, emitidoEm.plus(Duration.ofHours(1))));
        assertThat(emitido.expiraEm()).isEqualTo(Instant.parse("2026-12-19T15:00:00Z"));
        assertThat(emitido.token()).isEqualTo("token-de-dr.house");
    }

    @Test
    void usuarioInexistenteNaoEmite() {
        IUsuarioGateway ninguem = login -> Optional.empty();

        assertThatThrownBy(() -> EmitirTokenUseCase.create(ninguem, tokens, relogio).run("fantasma"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fantasma");
        assertThat(tokens.chamadas).isEmpty();
    }

    @Test
    void pacienteSemCadastroDePacienteNaoRecebeToken() {
        Usuario inconsistente = Usuario.reconstituir(UUID.fromString("d1000000-0000-4000-8000-000000000009"),
                "paciente.sem.cadastro", "$2a$10$hash", Perfil.PACIENTE,
                null, UUID.fromString("b1000000-0000-4000-8000-000000000009"), null);

        assertThatThrownBy(() -> EmitirTokenUseCase.create(login -> Optional.of(inconsistente), tokens, relogio)
                .run("paciente.sem.cadastro"))
                .isInstanceOf(DadosInconsistentesException.class);
        assertThat(tokens.chamadas).isEmpty();
    }

    @Test
    void medicoVinculadoAUmPacienteNaoRecebeToken() {
        Usuario inconsistente = Usuario.reconstituir(UUID.fromString("d1000000-0000-4000-8000-000000000008"),
                "medico.errado", "$2a$10$hash", Perfil.MEDICO,
                UUID.fromString("a1000000-0000-4000-8000-000000000001"), null, null);

        assertThatThrownBy(() -> EmitirTokenUseCase.create(login -> Optional.of(inconsistente), tokens, relogio)
                .run("medico.errado"))
                .isInstanceOf(DadosInconsistentesException.class);
        assertThat(tokens.chamadas).isEmpty();
    }

    private record Chamada(Usuario usuario, Instant emitidoEm, Instant expiraEm) {
    }

    private static final class TokenGatewaySimulado implements ITokenGateway {

        private final List<Chamada> chamadas = new ArrayList<>();

        @Override
        public String emitir(Usuario usuario, Instant emitidoEm, Instant expiraEm) {
            chamadas.add(new Chamada(usuario, emitidoEm, expiraEm));
            return "token-de-" + usuario.login();
        }
    }
}
