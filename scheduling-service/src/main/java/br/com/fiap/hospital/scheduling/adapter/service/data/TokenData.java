package br.com.fiap.hospital.scheduling.adapter.service.data;

import java.time.Instant;
import java.util.List;

/**
 * Os claims do token, já no formato do contrato (specs/001-autenticacao/contracts/jwt-claims.md).
 *
 * @param sub        login
 * @param uid        identificação do usuário
 * @param roles      perfis sem o prefixo {@code ROLE_}
 * @param patientId identificação do paciente, só no perfil PATIENT; {@code null} nos demais
 * @param iss        emissor
 * @param issuedAt  claim {@code iat}
 * @param expiresAt   claim {@code exp}
 */
public record TokenData(String sub, String uid, List<String> roles, String patientId, String iss,
                        Instant issuedAt, Instant expiresAt) {

    public TokenData {
        roles = List.copyOf(roles);
    }
}
