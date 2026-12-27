package br.com.fiap.hospital.scheduling.adapter.presenter.view;

import java.time.Instant;

/**
 * O token na forma da resposta do {@code POST /api/v1/auth/token} (research R6).
 *
 * @param token    o JWT
 * @param type     sempre {@code Bearer}
 * @param expiresAt instante do claim {@code exp}
 */
public record TokenView(String token, String type, Instant expiresAt) {
}
