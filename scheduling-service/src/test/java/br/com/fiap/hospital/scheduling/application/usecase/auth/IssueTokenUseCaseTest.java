package br.com.fiap.hospital.scheduling.application.usecase.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.scheduling.application.dto.IssuedTokenDTO;
import br.com.fiap.hospital.scheduling.application.gateway.ITokenGateway;
import br.com.fiap.hospital.scheduling.application.gateway.IUserGateway;
import br.com.fiap.hospital.scheduling.domain.entity.user.Role;
import br.com.fiap.hospital.scheduling.domain.entity.user.User;
import br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException;

/** Emissão do token sem Spring, com relógio fixo e gateways simulados (F1 CA1; research R4). */
class IssueTokenUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-19T14:00:00.750Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final FakeTokenGateway tokens = new FakeTokenGateway();

    @Test
    void F1_CA1_tokenIsValidForOneHour() {
        IssuedTokenDTO issued = IssueTokenUseCase.create(login -> Optional.of(TestUsers.DR_HOUSE), tokens, clock)
                .run("dr.house");

        Instant issuedAt = Instant.parse("2026-12-19T14:00:00Z");
        assertThat(tokens.calls).containsExactly(new Call(TestUsers.DR_HOUSE, issuedAt, issuedAt.plus(Duration.ofHours(1))));
        assertThat(issued.expiresAt()).isEqualTo(Instant.parse("2026-12-19T15:00:00Z"));
        assertThat(issued.token()).isEqualTo("token-de-dr.house");
    }

    @Test
    void unknownUserDoesNotIssue() {
        IUserGateway nobody = login -> Optional.empty();

        assertThatThrownBy(() -> IssueTokenUseCase.create(nobody, tokens, clock).run("ghost"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ghost");
        assertThat(tokens.calls).isEmpty();
    }

    @Test
    void patientWithoutPatientRecordDoesNotReceiveToken() {
        User inconsistent = User.restore(UUID.fromString("d1000000-0000-4000-8000-000000000009"),
                "patient.without.record", "$2a$10$hash", Role.PATIENT,
                null, UUID.fromString("b1000000-0000-4000-8000-000000000009"), null, null, null);

        assertThatThrownBy(() -> IssueTokenUseCase.create(login -> Optional.of(inconsistent), tokens, clock)
                .run("patient.without.record"))
                .isInstanceOf(InconsistentDataException.class);
        assertThat(tokens.calls).isEmpty();
    }

    @Test
    void doctorLinkedToPatientDoesNotReceiveToken() {
        User inconsistent = User.restore(UUID.fromString("d1000000-0000-4000-8000-000000000008"),
                "doctor.mismatch", "$2a$10$hash", Role.DOCTOR,
                UUID.fromString("a1000000-0000-4000-8000-000000000001"), null, null, null, null);

        assertThatThrownBy(() -> IssueTokenUseCase.create(login -> Optional.of(inconsistent), tokens, clock)
                .run("doctor.mismatch"))
                .isInstanceOf(InconsistentDataException.class);
        assertThat(tokens.calls).isEmpty();
    }

    private record Call(User user, Instant issuedAt, Instant expiresAt) {
    }

    private static final class FakeTokenGateway implements ITokenGateway {

        private final List<Call> calls = new ArrayList<>();

        @Override
        public String issue(User user, Instant issuedAt, Instant expiresAt) {
            calls.add(new Call(user, issuedAt, expiresAt));
            return "token-de-" + user.getLogin();
        }
    }
}
