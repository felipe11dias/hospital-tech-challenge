package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/**
 * A matriz de permissões do agendamento como regra, antes dos endpoints de F2 e F3 (research R11):
 * um alvo de teste anotado com as constantes de {@link Permissions}, num contexto mínimo com
 * {@code @EnableMethodSecurity}, chamado com a autenticação que a cadeia JWT monta a partir do
 * claim {@code roles}. Cobre todas as linhas da matriz do agendamento (SC-002).
 */
@SpringJUnitConfig(PermissionsTest.Context.class)
class PermissionsTest {

    @Autowired
    TestTarget target;

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void F1_CA11_patientCannotScheduleAppointment() {
        authenticateAs("PATIENT");

        assertThatThrownBy(target::scheduleAppointment).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void F1_CA12_nurseCannotRecordEncounter() {
        authenticateAs("NURSE");

        assertThatThrownBy(target::recordEncounter).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void F1_CA13_doctorCanRecordEncounter() {
        authenticateAs("DOCTOR");

        assertThatCode(target::recordEncounter).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}: DOCTOR={1}, NURSE={2}, PATIENT={3}")
    @MethodSource("matrix")
    void eachRowOfTheSchedulingMatrix(String action, boolean doctor, boolean nurse, boolean patient,
                                        Consumer<TestTarget> operation) {
        check("DOCTOR", doctor, operation);
        check("NURSE", nurse, operation);
        check("PATIENT", patient, operation);
    }

    @Test
    void tokenWithoutRolesPassesNoOperation() {
        authenticateAs();

        matrix().map(row -> (Consumer<TestTarget>) row.get()[4]).forEach(operation ->
                assertThatThrownBy(() -> operation.accept(target)).isInstanceOf(AccessDeniedException.class));
    }

    static Stream<Arguments> matrix() {
        return Stream.of(
                Arguments.of("Agendar consulta", true, true, false, (Consumer<TestTarget>) TestTarget::scheduleAppointment),
                Arguments.of("Ler uma consulta", true, true, false, (Consumer<TestTarget>) TestTarget::readAppointment),
                Arguments.of("Remarcar consulta", true, true, false, (Consumer<TestTarget>) TestTarget::rescheduleAppointment),
                Arguments.of("Cancelar consulta", true, true, false, (Consumer<TestTarget>) TestTarget::cancelAppointment),
                Arguments.of("Registrar atendimento", true, false, false,
                        (Consumer<TestTarget>) TestTarget::recordEncounter));
    }

    private void check(String role, boolean allowed, Consumer<TestTarget> operation) {
        authenticateAs(role);
        if (allowed) {
            assertThatCode(() -> operation.accept(target)).as(role).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> operation.accept(target)).as(role).isInstanceOf(AccessDeniedException.class);
        }
        SecurityContextHolder.clearContext();
    }

    /** A autenticação que a cadeia JWT monta: claim roles sem prefixo, authorities pelo conversor. */
    private static void authenticateAs(String... roles) {
        Jwt token = Jwt.withTokenValue("token-de-teste")
                .header("alg", "RS256")
                .subject("test-user")
                .claim("roles", List.of(roles))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(token, new RolesClaimAuthoritiesConverter().convert(token)));
    }

    /** Alvo de teste com uma operação por linha da matriz; não é endpoint (research R11). */
    static class TestTarget {

        @PreAuthorize(Permissions.SCHEDULE_APPOINTMENT)
        public void scheduleAppointment() {
        }

        @PreAuthorize(Permissions.READ_APPOINTMENT)
        public void readAppointment() {
        }

        @PreAuthorize(Permissions.RESCHEDULE_APPOINTMENT)
        public void rescheduleAppointment() {
        }

        @PreAuthorize(Permissions.CANCEL_APPOINTMENT)
        public void cancelAppointment() {
        }

        @PreAuthorize(Permissions.RECORD_ENCOUNTER)
        public void recordEncounter() {
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class Context {

        @Bean
        TestTarget testTarget() {
            return new TestTarget();
        }
    }
}
