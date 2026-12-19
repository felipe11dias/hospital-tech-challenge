package br.com.fiap.hospital.agendamento.adapter.datasource;

import java.util.Optional;

import br.com.fiap.hospital.agendamento.adapter.datasource.data.UsuarioData;

/** Origem dos usuários gravados, implementada pela persistência. */
public interface IUsuarioDataSource {

    /** O usuário com este login, com o perfil, ou vazio se não existir. */
    Optional<UsuarioData> buscarPorLogin(String login);
}
