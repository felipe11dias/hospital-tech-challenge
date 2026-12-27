package br.com.fiap.hospital.scheduling.adapter.gateway;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import br.com.fiap.hospital.scheduling.adapter.service.ITokenEncoder;
import br.com.fiap.hospital.scheduling.adapter.service.data.TokenData;
import br.com.fiap.hospital.scheduling.application.gateway.ITokenGateway;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;

/**
 * Traduz o usuário para os claims do contrato (specs/001-autenticacao/contracts/jwt-claims.md):
 * {@code sub} é o login, {@code uid} a identificação e {@code roles} o perfil sem o prefixo
 * {@code ROLE_} (ADR-007; research R9). O {@code patientId} só vai no token do PATIENT
 * (FR-005, CA5, CA6). A assinatura é do {@link ITokenEncoder}.
 */
public final class TokenGateway implements ITokenGateway {

    /** Claim {@code iss}; o decodificador dos dois serviços confere o mesmo valor. */
    public static final String ISSUER = "scheduling-service";

    private final ITokenEncoder encoder;

    private TokenGateway(ITokenEncoder encoder) {
        this.encoder = Objects.requireNonNull(encoder, "Codificador de token inválido");
    }

    public static TokenGateway create(ITokenEncoder encoder) {
        return new TokenGateway(encoder);
    }

    @Override
    public String issue(User user, Instant issuedAt, Instant expiresAt) {
        return encoder.encode(new TokenData(
                user.getLogin(),
                user.getId().toString(),
                List.of(user.getRole().name()),
                user.patientIdentification().map(UUID::toString).orElse(null),
                ISSUER,
                issuedAt,
                expiresAt));
    }
}
