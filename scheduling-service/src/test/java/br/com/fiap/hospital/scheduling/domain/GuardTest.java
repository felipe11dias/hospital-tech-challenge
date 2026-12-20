package br.com.fiap.hospital.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException;

class GuardTest {

    @Test
    void requireNonNullReturnsTheValueOrRejectsNull() {
        assertThat(Guard.requireNonNull("x", "m")).isEqualTo("x");
        assertThatThrownBy(() -> Guard.requireNonNull(null, "Valor inválido"))
                .isInstanceOf(InvariantViolationException.class)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Valor inválido");
    }

    @Test
    void requireNonBlankTrimsOrRejectsBlank() {
        assertThat(Guard.requireNonBlank("  a  ", "m")).isEqualTo("a");
        assertThatThrownBy(() -> Guard.requireNonBlank(null, "m")).isInstanceOf(InvariantViolationException.class);
        assertThatThrownBy(() -> Guard.requireNonBlank("  ", "m")).isInstanceOf(InvariantViolationException.class);
    }

    @Test
    void requireRejectsFalseCondition() {
        Guard.require(true, "m");
        assertThatThrownBy(() -> Guard.require(false, "Regra violada"))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessage("Regra violada");
    }

    @Test
    void trimToNullTurnsBlankIntoAbsence() {
        assertThat(Guard.trimToNull(null)).isNull();
        assertThat(Guard.trimToNull("  ")).isNull();
        assertThat(Guard.trimToNull(" a ")).isEqualTo("a");
    }
}
