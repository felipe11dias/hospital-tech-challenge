package br.com.fiap.hospital.agendamento.application.dto;

import java.time.Instant;

/**
 * O token emitido e o instante em que ele deixa de valer (research R6).
 *
 * @param token    o JWT assinado
 * @param expiraEm o instante do claim {@code exp}
 */
public record TokenEmitidoDTO(String token, Instant expiraEm) {
}
