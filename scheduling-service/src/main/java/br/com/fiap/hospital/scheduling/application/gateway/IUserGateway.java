package br.com.fiap.hospital.scheduling.application.gateway;

import java.util.Optional;

import br.com.fiap.hospital.scheduling.domain.entity.user.User;

/** Porta de leitura dos usuários do sistema (F1 FR-001). */
public interface IUserGateway {

    /** O usuário com este login, com o perfil carregado, ou vazio se não existir. */
    Optional<User> findByLogin(String login);
}
