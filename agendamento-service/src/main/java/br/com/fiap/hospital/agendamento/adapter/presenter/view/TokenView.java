package br.com.fiap.hospital.agendamento.adapter.presenter.view;

import java.time.Instant;

/**
 * O token na forma da resposta do {@code POST /api/v1/auth/token} (research R6).
 *
 * @param token    o JWT
 * @param tipo     sempre {@code Bearer}
 * @param expiraEm instante do claim {@code exp}
 */
public record TokenView(String token, String tipo, Instant expiraEm) {
}
