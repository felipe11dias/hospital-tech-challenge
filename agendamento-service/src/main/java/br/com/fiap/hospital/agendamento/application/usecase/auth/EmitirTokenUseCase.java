package br.com.fiap.hospital.agendamento.application.usecase.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import br.com.fiap.hospital.agendamento.application.dto.TokenEmitidoDTO;
import br.com.fiap.hospital.agendamento.application.gateway.ITokenGateway;
import br.com.fiap.hospital.agendamento.application.gateway.IUsuarioGateway;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/**
 * Emite o token de quem já se autenticou, válido por 1 hora (ADR-007; F1 FR-003, CA1; research R4).
 *
 * <p>Antes de emitir, confere a identificação de paciente do usuário (FR-005; research R5): o
 * PACIENTE sem cadastro de paciente não recebe token, porque o token dele não teria a que se referir.
 *
 * <p>O relógio entra por {@link Clock}, para o teste fixar o instante. Os instantes vão truncados
 * ao segundo, a precisão do JWT: o {@code expiraEm} da resposta é o mesmo do claim {@code exp}.
 */
public final class EmitirTokenUseCase {

    static final Duration VALIDADE = Duration.ofHours(1);

    private final IUsuarioGateway usuarios;
    private final ITokenGateway tokens;
    private final Clock relogio;

    private EmitirTokenUseCase(IUsuarioGateway usuarios, ITokenGateway tokens, Clock relogio) {
        this.usuarios = Objects.requireNonNull(usuarios, "Gateway de usuários inválido");
        this.tokens = Objects.requireNonNull(tokens, "Gateway de token inválido");
        this.relogio = Objects.requireNonNull(relogio, "Relógio inválido");
    }

    public static EmitirTokenUseCase create(IUsuarioGateway usuarios, ITokenGateway tokens, Clock relogio) {
        return new EmitirTokenUseCase(usuarios, tokens, relogio);
    }

    /**
     * @throws IllegalStateException se o login não existir: a emissão só acontece depois da
     *         autenticação, então a ausência é um estado inconsistente, não uma credencial errada
     * @throws br.com.fiap.hospital.agendamento.domain.exception.DadosInconsistentesException se o
     *         usuário for PACIENTE sem cadastro de paciente
     */
    public TokenEmitidoDTO run(String login) {
        Usuario usuario = usuarios.buscarPorLogin(login)
                .orElseThrow(() -> new IllegalStateException("Usuário autenticado não encontrado: " + login));
        usuario.identificacaoDePaciente();
        Instant emitidoEm = relogio.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiraEm = emitidoEm.plus(VALIDADE);
        return new TokenEmitidoDTO(tokens.emitir(usuario, emitidoEm, expiraEm), expiraEm);
    }
}
