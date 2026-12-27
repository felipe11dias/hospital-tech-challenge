package br.com.fiap.hospital.scheduling.domain.entity.user;

import java.util.Locale;

import br.com.fiap.hospital.scheduling.domain.Guard;
import br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException;

/**
 * Os três tipos de usuário do enunciado (F1 FR-001). O domínio não conhece o prefixo
 * {@code ROLE_} do Spring Security: a tradução fica no gateway (ADR-007, ADR-013).
 */
public enum Role {
    DOCTOR,
    NURSE,
    PATIENT;

    /** Converte o nome textual, recusando valores desconhecidos com mensagem de domínio. */
    public static Role from(String name) {
        String normalized = Guard.requireNonBlank(name, "Perfil inválido").toUpperCase(Locale.ROOT);
        for (Role candidate : values()) {
            if (candidate.name().equals(normalized)) {
                return candidate;
            }
        }
        throw new InvariantViolationException("Perfil inválido: " + name);
    }
}
