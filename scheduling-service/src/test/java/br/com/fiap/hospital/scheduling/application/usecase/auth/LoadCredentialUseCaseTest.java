package br.com.fiap.hospital.scheduling.application.usecase.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.scheduling.application.dto.CredentialDTO;
import br.com.fiap.hospital.scheduling.application.gateway.IUserGateway;
import br.com.fiap.hospital.scheduling.domain.entity.user.Role;

/** A credencial entregue à autenticação (research R1). */
class LoadCredentialUseCaseTest {

    private final IUserGateway users =
            login -> "dr.house".equals(login) ? Optional.of(TestUsers.DR_HOUSE) : Optional.empty();

    @Test
    void returnsLoginHashAndRole() {
        assertThat(LoadCredentialUseCase.create(users).run("dr.house"))
                .contains(new CredentialDTO("dr.house", "$2a$10$hash", Role.DOCTOR));
    }

    @Test
    void unknownLoginReturnsEmpty() {
        assertThat(LoadCredentialUseCase.create(users).run("fantasma")).isEmpty();
    }

    @Test
    void blankLoginReturnsEmptyWithoutQuerying() {
        IUserGateway failure = login -> {
            throw new AssertionError("não deveria consultar");
        };

        assertThat(LoadCredentialUseCase.create(failure).run(" ")).isEmpty();
        assertThat(LoadCredentialUseCase.create(failure).run(null)).isEmpty();
    }

    @Test
    void doesNotExposeHashInToString() {
        assertThat(new CredentialDTO("dr.house", "$2a$10$hash", Role.DOCTOR).toString()).doesNotContain("$2a$");
    }
}
