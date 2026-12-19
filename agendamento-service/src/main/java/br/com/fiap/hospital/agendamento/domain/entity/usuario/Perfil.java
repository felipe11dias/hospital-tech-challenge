package br.com.fiap.hospital.agendamento.domain.entity.usuario;

/**
 * Os três tipos de usuário do enunciado (F1 FR-001). O domínio não conhece o prefixo
 * {@code ROLE_} do Spring Security: a tradução fica no gateway (ADR-007, ADR-013).
 */
public enum Perfil {
    MEDICO,
    ENFERMEIRO,
    PACIENTE
}
