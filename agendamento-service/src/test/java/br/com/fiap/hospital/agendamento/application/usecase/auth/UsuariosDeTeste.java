package br.com.fiap.hospital.agendamento.application.usecase.auth;

import java.util.UUID;

import br.com.fiap.hospital.agendamento.domain.entity.usuario.Perfil;
import br.com.fiap.hospital.agendamento.domain.entity.usuario.Usuario;

final class UsuariosDeTeste {

    static final Usuario DR_HOUSE = Usuario.reconstituir(
            UUID.fromString("d1000000-0000-4000-8000-000000000001"), "dr.house", "$2a$10$hash", Perfil.MEDICO,
            null, UUID.fromString("b1000000-0000-4000-8000-000000000001"), null);

    private UsuariosDeTeste() {
    }
}
