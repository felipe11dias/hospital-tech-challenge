package br.com.fiap.hospital.agendamento.application.gateway;

import java.util.Optional;

import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/** Porta de leitura dos usuários do sistema (F1 FR-001). */
public interface IUsuarioGateway {

    /** O usuário com este login, com o perfil carregado, ou vazio se não existir. */
    Optional<Usuario> buscarPorLogin(String login);
}
