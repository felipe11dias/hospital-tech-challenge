package br.com.fiap.hospital.scheduling.application.usecase.auth;

import java.util.UUID;

import br.com.fiap.hospital.scheduling.domain.entity.user.Role;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;

final class TestUsers {

    static final User DR_HOUSE = User.restore(
            UUID.fromString("d1000000-0000-4000-8000-000000000001"), "dr.house", "$2a$10$hash", Role.DOCTOR,
            null, UUID.fromString("b1000000-0000-4000-8000-000000000001"), null, null, null);

    private TestUsers() {
    }
}
