package br.com.fiap.hospital.scheduling.application.gateway;

import java.time.Instant;

import br.com.fiap.hospital.scheduling.domain.entity.user.User;

/** Porta de emissão do token de acesso (ADR-007). O formato e a assinatura ficam do lado de fora. */
public interface ITokenGateway {

    /** O token assinado do usuário, válido de {@code issuedAt} até {@code expiresAt}. */
    String issue(User user, Instant issuedAt, Instant expiresAt);
}
