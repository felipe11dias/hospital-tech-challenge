package br.com.fiap.hospital.agendamento.application.dto;

import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;

/**
 * O que a autenticação precisa para conferir a senha: login, hash e perfil (research R1).
 *
 * @param login     login do usuário
 * @param senhaHash hash BCrypt da senha
 * @param perfil    perfil do usuário
 */
public record CredencialDTO(String login, String senhaHash, Perfil perfil) {

    @Override
    public String toString() {
        return "CredencialDTO[login=" + login + ", perfil=" + perfil + "]";
    }
}
