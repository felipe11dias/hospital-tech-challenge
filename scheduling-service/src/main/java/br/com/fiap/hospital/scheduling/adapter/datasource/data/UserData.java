package br.com.fiap.hospital.scheduling.adapter.datasource.data;

import java.time.Instant;
import java.util.UUID;

/**
 * Um usuário como está no banco. O {@code role} vem com o prefixo, como na tabela
 * ({@code ROLE_DOCTOR}); a tradução para o domínio é do {@code UserGateway} (research R9).
 *
 * @param id            identificação do usuário
 * @param login         login
 * @param passwordHash  hash BCrypt da senha
 * @param role          nome do perfil com o prefixo {@code ROLE_}, ou {@code null} se o usuário não tiver perfil
 * @param patientId     vínculo com o paciente, se houver
 * @param doctorId      vínculo com o médico, se houver
 * @param nurseId       vínculo com o enfermeiro, se houver
 * @param createdAt     quando a linha foi criada
 * @param lastUpdatedAt quando a linha foi alterada pela última vez
 */
public record UserData(UUID id, String login, String passwordHash, String role,
                       UUID patientId, UUID doctorId, UUID nurseId,
                       Instant createdAt, Instant lastUpdatedAt) {

    @Override
    public String toString() {
        return "UserData[id=" + id + ", login=" + login + ", role=" + role + "]";
    }
}
