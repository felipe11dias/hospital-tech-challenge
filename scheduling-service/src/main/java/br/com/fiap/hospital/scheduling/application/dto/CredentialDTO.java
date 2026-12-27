package br.com.fiap.hospital.scheduling.application.dto;

import br.com.fiap.hospital.scheduling.domain.entity.user.Role;

/**
 * O que a autenticação precisa para conferir a senha: login, hash e perfil (research R1).
 *
 * @param login     login do usuário
 * @param passwordHash hash BCrypt da senha
 * @param role    perfil do usuário
 */
public record CredentialDTO(String login, String passwordHash, Role role) {

    @Override
    public String toString() {
        return "CredentialDTO[login=" + login + ", role=" + role + "]";
    }
}
