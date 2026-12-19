package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.auth;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

import br.com.fiap.hospital.agendamento.adapter.presenter.view.TokenView;

/**
 * Corpo do {@code 200} de {@code POST /api/v1/auth/token} (contracts/auth-token.openapi.yaml).
 *
 * @param token    o JWT, para o cabeçalho {@code Authorization: Bearer}
 * @param tipo     sempre {@code Bearer}
 * @param expiraEm instante em que o token deixa de valer (UTC)
 */
@Schema(name = "TokenResponse")
public record TokenResponse(String token, String tipo, Instant expiraEm) {

    static TokenResponse de(TokenView view) {
        return new TokenResponse(view.token(), view.tipo(), view.expiraEm());
    }
}
