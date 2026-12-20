package br.com.fiap.hospital.scheduling.domain.entity.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException;

class RoleTest {

    @ParameterizedTest
    @CsvSource({"DOCTOR, DOCTOR", "nurse, NURSE", "' Patient ', PATIENT"})
    void convertsKnownNames(String name, Role expected) {
        assertThat(Role.from(name)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "ADMIN", "ROLE_DOCTOR"})
    void rejectsUnknownNames(String name) {
        assertThatThrownBy(() -> Role.from(name)).isInstanceOf(InvariantViolationException.class);
    }
}
