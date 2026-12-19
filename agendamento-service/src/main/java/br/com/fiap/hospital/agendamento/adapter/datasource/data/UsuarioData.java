package br.com.fiap.hospital.agendamento.adapter.datasource.data;

import java.util.UUID;

/**
 * Um usuário como está no banco. O {@code perfil} vem com o prefixo, como na tabela
 * ({@code ROLE_MEDICO}); a tradução para o domínio é do {@code UsuarioGateway} (research R9).
 *
 * @param id           identificação do usuário
 * @param login        login
 * @param senhaHash    hash BCrypt da senha
 * @param perfil       nome do perfil com o prefixo {@code ROLE_}, ou {@code null} se o usuário não tiver perfil
 * @param pacienteId   vínculo com o paciente, se houver
 * @param medicoId     vínculo com o médico, se houver
 * @param enfermeiroId vínculo com o enfermeiro, se houver
 */
public record UsuarioData(UUID id, String login, String senhaHash, String perfil,
                          UUID pacienteId, UUID medicoId, UUID enfermeiroId) {

    @Override
    public String toString() {
        return "UsuarioData[id=" + id + ", login=" + login + ", perfil=" + perfil + "]";
    }
}
