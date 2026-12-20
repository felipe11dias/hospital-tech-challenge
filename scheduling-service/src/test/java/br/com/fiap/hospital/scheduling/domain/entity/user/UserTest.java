package br.com.fiap.hospital.scheduling.domain.entity.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException;
import br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException;

/** Invariantes do usuário, sem Spring e sem mocks (F1 FR-001, FR-013): aceita o válido, recusa o inválido. */
class UserTest {

    private static final UUID ID = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    private static final UUID DOCTOR = UUID.fromString("b1000000-0000-4000-8000-000000000001");
    private static final UUID NURSE = UUID.fromString("c1000000-0000-4000-8000-000000000001");
    private static final UUID PATIENT = UUID.fromString("a1000000-0000-4000-8000-000000000001");
    private static final String HASH = "$2a$10$hash";
    private static final Instant CREATED = Instant.parse("2026-12-18T10:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-12-19T10:00:00Z");

    private static User doctor() {
        return User.restore(ID, "dr.house", HASH, Role.DOCTOR, null, DOCTOR, null, CREATED, UPDATED);
    }

    @Test
    void createsNewUserWithoutIdOrAudit() {
        User user = User.create("dr.house", HASH, Role.DOCTOR, null, DOCTOR, null);

        assertThat(user.getId()).isNull();
        assertThat(user.getCreatedAt()).isNull();
        assertThat(user.getLastUpdatedAt()).isNull();
        assertThat(user.getLogin()).isEqualTo("dr.house");
        assertThat(user.getRole()).isEqualTo(Role.DOCTOR);
        assertThat(user.getDoctorId()).isEqualTo(DOCTOR);
    }

    @Test
    void restoresValidUser() {
        User user = doctor();

        assertThat(user.getId()).isEqualTo(ID);
        assertThat(user.getLogin()).isEqualTo("dr.house");
        assertThat(user.getPasswordHash()).isEqualTo(HASH);
        assertThat(user.getRole()).isEqualTo(Role.DOCTOR);
        assertThat(user.getDoctorId()).isEqualTo(DOCTOR);
        assertThat(user.getPatientId()).isNull();
        assertThat(user.getNurseId()).isNull();
        assertThat(user.getCreatedAt()).isEqualTo(CREATED);
        assertThat(user.getLastUpdatedAt()).isEqualTo(UPDATED);
    }

    @Test
    void restoreRequiresId() {
        assertThatThrownBy(() -> User.restore(null, "dr.house", HASH, Role.DOCTOR, null, DOCTOR, null, CREATED, UPDATED))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("identificação");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rejectsBlankLogin(String login) {
        assertThatThrownBy(() -> User.create(login, HASH, Role.DOCTOR, null, DOCTOR, null))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("login");
    }

    @Test
    void trimsLogin() {
        assertThat(User.create("  dr.house ", HASH, Role.DOCTOR, null, DOCTOR, null).getLogin()).isEqualTo("dr.house");
    }

    @Test
    void rejectsLoginOverSixtyCharacters() {
        String login = "a".repeat(User.MAX_LOGIN_LENGTH + 1);

        assertThatThrownBy(() -> User.create(login, HASH, Role.DOCTOR, null, DOCTOR, null))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("60");
    }

    @Test
    void acceptsSixtyCharacterLogin() {
        String login = "a".repeat(User.MAX_LOGIN_LENGTH);

        assertThat(User.create(login, HASH, Role.DOCTOR, null, DOCTOR, null).getLogin()).hasSize(60);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void rejectsBlankHash(String hash) {
        assertThatThrownBy(() -> User.create("dr.house", hash, Role.DOCTOR, null, DOCTOR, null))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("hash");
    }

    @Test
    void rejectsMissingRole() {
        assertThatThrownBy(() -> User.create("dr.house", HASH, null, null, DOCTOR, null))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("perfil");
    }

    @Test
    void rejectsUserWithoutPersonRecord() {
        assertThatThrownBy(() -> User.create("dr.house", HASH, Role.DOCTOR, null, null, null))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("exatamente um cadastro");
    }

    @Test
    void rejectsUserWithTwoPersonRecords() {
        assertThatThrownBy(() -> User.create("dr.house", HASH, Role.DOCTOR, PATIENT, DOCTOR, null))
                .isInstanceOf(InvariantViolationException.class)
                .hasMessageContaining("exatamente um cadastro");
    }

    @Test
    void restoreValidatesLikeCreate() {
        assertThatThrownBy(() -> User.restore(ID, " ", HASH, Role.DOCTOR, null, DOCTOR, null, CREATED, UPDATED))
                .isInstanceOf(InvariantViolationException.class);
        assertThatThrownBy(() -> User.restore(ID, "dr.house", HASH, Role.DOCTOR, null, null, null, CREATED, UPDATED))
                .isInstanceOf(InvariantViolationException.class);
    }

    @Test
    void settersRevalidateAndKeepTheUserUnchangedOnFailure() {
        User user = doctor();

        assertThatThrownBy(() -> user.setLogin(" ")).isInstanceOf(InvariantViolationException.class);
        assertThatThrownBy(() -> user.changePasswordHash("")).isInstanceOf(InvariantViolationException.class);
        assertThatThrownBy(() -> user.setRole(null)).isInstanceOf(InvariantViolationException.class);
        assertThatThrownBy(() -> user.linkPerson(PATIENT, DOCTOR, null)).isInstanceOf(InvariantViolationException.class);

        assertThat(user.getLogin()).isEqualTo("dr.house");
        assertThat(user.getPasswordHash()).isEqualTo(HASH);
        assertThat(user.getRole()).isEqualTo(Role.DOCTOR);
        assertThat(user.getDoctorId()).isEqualTo(DOCTOR);
        assertThat(user.getPatientId()).isNull();
    }

    @Test
    void settersChangeValidValues() {
        User user = doctor();

        user.setLogin("dr.gregory");
        user.changePasswordHash("$2a$10$other");
        user.setRole(Role.NURSE);
        user.linkPerson(null, null, NURSE);

        assertThat(user.getLogin()).isEqualTo("dr.gregory");
        assertThat(user.getPasswordHash()).isEqualTo("$2a$10$other");
        assertThat(user.getRole()).isEqualTo(Role.NURSE);
        assertThat(user.getNurseId()).isEqualTo(NURSE);
        assertThat(user.getDoctorId()).isNull();
        assertThat(user.getId()).isEqualTo(ID);
    }

    @Test
    void patientIdentificationIsTheirPatientRecord() {
        User patient = User.create("paciente.maria", HASH, Role.PATIENT, PATIENT, null, null);

        assertThat(patient.patientIdentification()).contains(PATIENT);
    }

    @Test
    void doctorPatientIdentificationIsEmpty() {
        assertThat(doctor().patientIdentification()).isEmpty();
    }

    @Test
    void nursePatientIdentificationIsEmpty() {
        assertThat(User.create("enf.ana", HASH, Role.NURSE, null, null, NURSE).patientIdentification()).isEmpty();
    }

    @Test
    void patientWithoutPatientRecordIsInconsistentData() {
        User inconsistent = User.restore(ID, "patient.without.record", HASH, Role.PATIENT, null, DOCTOR, null,
                CREATED, UPDATED);

        assertThatThrownBy(inconsistent::patientIdentification)
                .isInstanceOf(InconsistentDataException.class)
                .hasMessageContaining(ID.toString());
    }

    @Test
    void personOfTheRoleTypePassesTheCheck() {
        doctor().checkPersonMatchesRole();
        User.create("enf.ana", HASH, Role.NURSE, null, null, NURSE).checkPersonMatchesRole();
        User.create("paciente.maria", HASH, Role.PATIENT, PATIENT, null, null).checkPersonMatchesRole();
    }

    @Test
    void doctorLinkedToPatientIsInconsistentData() {
        User inconsistent = User.restore(ID, "doctor.mismatch", HASH, Role.DOCTOR, PATIENT, null, null, CREATED, UPDATED);

        assertThatThrownBy(inconsistent::checkPersonMatchesRole)
                .isInstanceOf(InconsistentDataException.class)
                .hasMessageContaining("DOCTOR");
    }

    @Test
    void nurseLinkedToDoctorIsInconsistentData() {
        User inconsistent = User.create("nurse.mismatch", HASH, Role.NURSE, null, DOCTOR, null);

        assertThatThrownBy(inconsistent::checkPersonMatchesRole).isInstanceOf(InconsistentDataException.class);
    }

    @Test
    void patientLinkedToDoctorFailsTheCheck() {
        User inconsistent = User.create("patient.mismatch", HASH, Role.PATIENT, null, DOCTOR, null);

        assertThatThrownBy(inconsistent::checkPersonMatchesRole).isInstanceOf(InconsistentDataException.class);
    }
}
