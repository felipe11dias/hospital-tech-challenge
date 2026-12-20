package br.com.fiap.hospital.scheduling.domain.entity.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException;

/** Invariantes do usuário, sem Spring (F1 FR-001, FR-013). */
class UserTest {

    private static final UUID ID = UUID.fromString("d1000000-0000-4000-8000-000000000001");
    private static final UUID DOCTOR = UUID.fromString("b1000000-0000-4000-8000-000000000001");
    private static final UUID PATIENT = UUID.fromString("a1000000-0000-4000-8000-000000000001");
    private static final String HASH = "$2a$10$hash";

    @Test
    void rebuildsValidUser() {
        User user = User.reconstitute(ID, "dr.house", HASH, Role.DOCTOR, null, DOCTOR, null);

        assertThat(user.id()).isEqualTo(ID);
        assertThat(user.login()).isEqualTo("dr.house");
        assertThat(user.passwordHash()).isEqualTo(HASH);
        assertThat(user.role()).isEqualTo(Role.DOCTOR);
        assertThat(user.doctorId()).contains(DOCTOR);
        assertThat(user.patientId()).isEmpty();
        assertThat(user.nurseId()).isEmpty();
    }

    @Test
    void rejectsEmptyLogin() {
        assertThatThrownBy(() -> User.reconstitute(ID, " ", HASH, Role.DOCTOR, null, DOCTOR, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("login");
    }

    @Test
    void rejectsLoginOverSixtyCharacters() {
        String login = "a".repeat(User.MAX_LOGIN_LENGTH + 1);

        assertThatThrownBy(() -> User.reconstitute(ID, login, HASH, Role.DOCTOR, null, DOCTOR, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60");
    }

    @Test
    void acceptsSixtyCharacterLogin() {
        String login = "a".repeat(User.MAX_LOGIN_LENGTH);

        assertThat(User.reconstitute(ID, login, HASH, Role.DOCTOR, null, DOCTOR, null).login()).hasSize(60);
    }

    @Test
    void rejectsMissingRole() {
        assertThatThrownBy(() -> User.reconstitute(ID, "dr.house", HASH, null, null, DOCTOR, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("perfil");
    }

    @Test
    void rejectsMissingHash() {
        assertThatThrownBy(() -> User.reconstitute(ID, "dr.house", "", Role.DOCTOR, null, DOCTOR, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hash");
    }

    @Test
    void rejectsUserWithoutPersonRecord() {
        assertThatThrownBy(() -> User.reconstitute(ID, "dr.house", HASH, Role.DOCTOR, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exatamente um cadastro");
    }

    @Test
    void rejectsUserWithTwoPersonRecords() {
        assertThatThrownBy(() -> User.reconstitute(ID, "dr.house", HASH, Role.DOCTOR, PATIENT, DOCTOR, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exatamente um cadastro");
    }

    @Test
    void patientIdentificationIsTheirPatientRecord() {
        User patient = User.reconstitute(ID, "paciente.maria", HASH, Role.PATIENT, PATIENT, null, null);

        assertThat(patient.patientIdentification()).contains(PATIENT);
    }

    @Test
    void doctorPatientIdentificationIsEmpty() {
        assertThat(User.reconstitute(ID, "dr.house", HASH, Role.DOCTOR, null, DOCTOR, null)
                .patientIdentification()).isEmpty();
    }

    @Test
    void nursePatientIdentificationIsEmpty() {
        UUID nurse = UUID.fromString("c1000000-0000-4000-8000-000000000001");

        assertThat(User.reconstitute(ID, "enf.ana", HASH, Role.NURSE, null, null, nurse)
                .patientIdentification()).isEmpty();
    }

    @Test
    void patientWithoutPatientRecordIsInconsistentData() {
        User inconsistent = User.reconstitute(ID, "patient.without.record", HASH, Role.PATIENT, null, DOCTOR, null);

        assertThatThrownBy(inconsistent::patientIdentification)
                .isInstanceOf(InconsistentDataException.class)
                .hasMessageContaining(ID.toString());
    }

    @Test
    void personOfTheRoleTypePassesTheCheck() {
        UUID nurse = UUID.fromString("c1000000-0000-4000-8000-000000000001");

        User.reconstitute(ID, "dr.house", HASH, Role.DOCTOR, null, DOCTOR, null).checkPersonMatchesRole();
        User.reconstitute(ID, "enf.ana", HASH, Role.NURSE, null, null, nurse).checkPersonMatchesRole();
        User.reconstitute(ID, "paciente.maria", HASH, Role.PATIENT, PATIENT, null, null).checkPersonMatchesRole();
    }

    @Test
    void doctorLinkedToPatientIsInconsistentData() {
        User inconsistent = User.reconstitute(ID, "doctor.mismatch", HASH, Role.DOCTOR, PATIENT, null, null);

        assertThatThrownBy(inconsistent::checkPersonMatchesRole)
                .isInstanceOf(InconsistentDataException.class)
                .hasMessageContaining("DOCTOR");
    }

    @Test
    void nurseLinkedToDoctorIsInconsistentData() {
        User inconsistent = User.reconstitute(ID, "nurse.mismatch", HASH, Role.NURSE, null, DOCTOR, null);

        assertThatThrownBy(inconsistent::checkPersonMatchesRole).isInstanceOf(InconsistentDataException.class);
    }

    @Test
    void patientLinkedToDoctorFailsTheCheck() {
        User inconsistent = User.reconstitute(ID, "patient.mismatch", HASH, Role.PATIENT, null, DOCTOR, null);

        assertThatThrownBy(inconsistent::checkPersonMatchesRole).isInstanceOf(InconsistentDataException.class);
    }

    @Test
    void equalityById() {
        User one = User.reconstitute(ID, "dr.house", HASH, Role.DOCTOR, null, DOCTOR, null);
        User other = User.reconstitute(ID, "other.login", HASH, Role.DOCTOR, null, DOCTOR, null);

        assertThat(one).isEqualTo(other).hasSameHashCodeAs(other);
        assertThat(one.toString()).doesNotContain(HASH);
    }
}
