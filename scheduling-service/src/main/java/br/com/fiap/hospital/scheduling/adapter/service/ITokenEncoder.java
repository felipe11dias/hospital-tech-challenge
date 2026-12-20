package br.com.fiap.hospital.scheduling.adapter.service;

import br.com.fiap.hospital.scheduling.adapter.service.data.TokenData;

/** Codifica e assina os claims do token, implementado pelo módulo de token. */
public interface ITokenEncoder {

    String encode(TokenData data);
}
