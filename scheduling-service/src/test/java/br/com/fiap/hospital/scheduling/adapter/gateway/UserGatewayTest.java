package br.com.fiap.hospital.scheduling.adapter.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.scheduling.adapter.datasource.data.UserData;
import br.com.fiap.hospital.scheduling.domain.entity.user.Role;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;

/** Banco → domínio: o prefixo {@code ROLE_} sai na leitura (research R9). */
class UserGatewayTest {

    private static final UUID ID = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    private static final UUID DOCTOR = UUID.fromString("b1000000-0000-4000-8000-000000000001");
    private static final Instant CREATED = Instant.parse("2026-12-18T10:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-12-19T10:00:00Z");

    @ParameterizedTest
    @CsvSource({"ROLE_DOCTOR, DOCTOR", "ROLE_NURSE, NURSE", "ROLE_PATIENT, PATIENT"})
    void stripsPrefixFromStoredRole(String stored, Role expected) {
        assertThat(UserGateway.roleOf(stored)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"DOCTOR", "ROLE_ADMIN", "role_doctor"})
    void rejectsStoredRoleOutsidePattern(String stored) {
        assertThatThrownBy(() -> UserGateway.roleOf(stored)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rebuildsUserWithLinks() {
        UserData data = new UserData(ID, "dr.house", "$2a$10$hash", "ROLE_DOCTOR", null, DOCTOR, null, CREATED, UPDATED);

        Optional<User> user = UserGateway.create(login -> Optional.of(data)).findByLogin("dr.house");

        assertThat(user).hasValueSatisfying(u -> {
            assertThat(u.getId()).isEqualTo(ID);
            assertThat(u.getRole()).isEqualTo(Role.DOCTOR);
            assertThat(u.getDoctorId()).isEqualTo(DOCTOR);
            assertThat(u.getCreatedAt()).isEqualTo(CREATED);
            assertThat(u.getLastUpdatedAt()).isEqualTo(UPDATED);
        });
    }

    @Test
    void unknownLoginReturnsEmpty() {
        assertThat(UserGateway.create(login -> Optional.empty()).findByLogin("ghost")).isEmpty();
    }
}
