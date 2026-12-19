package br.com.fiap.hospital.agendamento.adapter.service.data;

import java.time.Instant;
import java.util.List;

/**
 * Os claims do token, já no formato do contrato (specs/001-autenticacao/contracts/jwt-claims.md).
 *
 * @param sub        login
 * @param uid        identificação do usuário
 * @param roles      perfis sem o prefixo {@code ROLE_}
 * @param pacienteId identificação do paciente, só no perfil PACIENTE; {@code null} nos demais
 * @param iss        emissor
 * @param emitidoEm  claim {@code iat}
 * @param expiraEm   claim {@code exp}
 */
public record TokenData(String sub, String uid, List<String> roles, String pacienteId, String iss,
                        Instant emitidoEm, Instant expiraEm) {

    public TokenData {
        roles = List.copyOf(roles);
    }
}
