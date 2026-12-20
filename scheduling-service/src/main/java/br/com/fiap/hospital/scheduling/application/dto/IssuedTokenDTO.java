package br.com.fiap.hospital.scheduling.application.dto;

import java.time.Instant;

/**
 * O token emitido e o instante em que ele deixa de valer (research R6).
 *
 * @param token    o JWT assinado
 * @param expiresAt o instante do claim {@code exp}
 */
public record IssuedTokenDTO(String token, Instant expiresAt) {
}
