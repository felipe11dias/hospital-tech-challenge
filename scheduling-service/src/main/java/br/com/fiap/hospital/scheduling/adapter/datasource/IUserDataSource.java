package br.com.fiap.hospital.scheduling.adapter.datasource;

import java.util.Optional;

import br.com.fiap.hospital.scheduling.adapter.datasource.data.UserData;

/** Origem dos usuários gravados, implementada pela persistência. */
public interface IUserDataSource {

    /** O usuário com este login, com o perfil, ou vazio se não existir. */
    Optional<UserData> findByLogin(String login);
}
