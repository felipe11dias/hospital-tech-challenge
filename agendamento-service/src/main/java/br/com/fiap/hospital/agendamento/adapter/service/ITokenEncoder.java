package br.com.fiap.hospital.agendamento.adapter.service;

import br.com.fiap.hospital.agendamento.adapter.service.data.TokenData;

/** Codifica e assina os claims do token, implementado pelo módulo de token. */
public interface ITokenEncoder {

    String codificar(TokenData dados);
}
