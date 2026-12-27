package br.com.fiap.hospital.scheduling.adapter.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.scheduling.adapter.presenter.AuthPresenterAccess;
import br.com.fiap.hospital.scheduling.adapter.service.data.TokenData;
import br.com.fiap.hospital.scheduling.domain.entity.user.Role;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;

/** Domínio → claims: {@code roles} vai sem o prefixo; a authority do verificador o recoloca (research R9). */
class TokenGatewayTest {

    private static final Instant ISSUED_AT = Instant.parse("2026-12-19T14:00:00Z");
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-19T15:00:00Z");

    @Test
    void buildsTheContractClaims() {
        UUID id = UUID.fromString("d1000000-0000-4000-8000-000000000002");
        User nurse = User.restore(id, "enf.ana", "$2a$10$hash", Role.NURSE,
                null, null, UUID.fromString("c1000000-0000-4000-8000-000000000001"), null, null);
        AtomicReference<TokenData> received = new AtomicReference<>();

        String token = TokenGateway.create(data -> {
            received.set(data);
            return "assinado";
        }).issue(nurse, ISSUED_AT, EXPIRES_AT);

        assertThat(token).isEqualTo("assinado");
        assertThat(received.get()).isEqualTo(new TokenData("enf.ana", id.toString(), List.of("NURSE"), null,
                "scheduling-service", ISSUED_AT, EXPIRES_AT));
    }

    @Test
    void F1_CA5_patientTokenCarriesPatientId() {
        UUID mariaId = UUID.fromString("a1000000-0000-4000-8000-000000000001");
        User patient = User.restore(UUID.fromString("d1000000-0000-4000-8000-000000000003"),
                "paciente.maria", "$2a$10$hash", Role.PATIENT, mariaId, null, null, null, null);

        TokenData data = claimsOf(patient);

        assertThat(data.patientId()).isEqualTo(mariaId.toString());
        assertThat(data.roles()).containsExactly("PATIENT");
    }

    @Test
    void F1_CA6_doctorTokenHasNoPatientId() {
        User doctor = User.restore(UUID.fromString("d1000000-0000-4000-8000-000000000001"),
                "dr.house", "$2a$10$hash", Role.DOCTOR, null, UUID.fromString("b1000000-0000-4000-8000-000000000001"), null, null, null);

        assertThat(claimsOf(doctor).patientId()).isNull();
    }

    private static TokenData claimsOf(User user) {
        AtomicReference<TokenData> received = new AtomicReference<>();
        TokenGateway.create(data -> {
            received.set(data);
            return "assinado";
        }).issue(user, ISSUED_AT, EXPIRES_AT);
        return received.get();
    }

    @Test
    void rolesNeverCarryThePrefix() {
        for (Role role : Role.values()) {
            assertThat(role.name()).doesNotStartWith("ROLE_");
        }
        assertThat(AuthPresenterAccess.authorityOf(Role.DOCTOR)).isEqualTo("ROLE_DOCTOR");
    }
}
