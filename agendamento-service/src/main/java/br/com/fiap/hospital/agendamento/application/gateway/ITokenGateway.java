package br.com.fiap.hospital.agendamento.application.gateway;

import java.time.Instant;

import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

/** Porta de emissão do token de acesso (ADR-007). O formato e a assinatura ficam do lado de fora. */
public interface ITokenGateway {

    /** O token assinado do usuário, válido de {@code emitidoEm} até {@code expiraEm}. */
    String emitir(Usuario usuario, Instant emitidoEm, Instant expiraEm);
}
