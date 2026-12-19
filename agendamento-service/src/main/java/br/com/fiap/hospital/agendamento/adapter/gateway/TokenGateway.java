package br.com.fiap.hospital.agendamento.adapter.gateway;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import br.com.fiap.hospital.agendamento.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.agendamento.adapter.service.data.TokenData;
import br.com.fiap.hospital.agendamento.application.gateway.ITokenGateway;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/**
 * Traduz o usuário para os claims do contrato (specs/001-autenticacao/contracts/jwt-claims.md):
 * {@code sub} é o login, {@code uid} a identificação e {@code roles} o perfil sem o prefixo
 * {@code ROLE_} (ADR-007; research R9). O {@code pacienteId} só vai no token do PACIENTE
 * (FR-005, CA5, CA6). A assinatura é do {@link ITokenEncoder}.
 */
public final class TokenGateway implements ITokenGateway {

    /** Claim {@code iss}; o decodificador dos dois serviços confere o mesmo valor. */
    public static final String EMISSOR = "agendamento-service";

    private final ITokenEncoder codificador;

    private TokenGateway(ITokenEncoder codificador) {
        this.codificador = Objects.requireNonNull(codificador, "Codificador de token inválido");
    }

    public static TokenGateway create(ITokenEncoder codificador) {
        return new TokenGateway(codificador);
    }

    @Override
    public String emitir(Usuario usuario, Instant emitidoEm, Instant expiraEm) {
        return codificador.codificar(new TokenData(
                usuario.login(),
                usuario.id().toString(),
                List.of(usuario.perfil().name()),
                usuario.identificacaoDePaciente().map(UUID::toString).orElse(null),
                EMISSOR,
                emitidoEm,
                expiraEm));
    }
}
