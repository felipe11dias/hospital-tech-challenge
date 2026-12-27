package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

/**
 * A matriz de permissões do agendamento (F1 FR-008, "Matriz de permissões"; ADR-011), uma
 * expressão de {@code @PreAuthorize} por linha. Os {@code *RestController} de F2 e F3 anotam as
 * operações com estas constantes; a regra vive num lugar só e é provada antes dos endpoints
 * existirem (research R11).
 *
 * <p>Perfil sem permissão recebe 403, e não 401: o token é válido, falta autorização.
 */
public final class Permissions {

    private static final String PROFESSIONAL = "hasAnyRole('DOCTOR','NURSE')";

    /** Agendar consulta: médico e enfermeiro. */
    public static final String SCHEDULE_APPOINTMENT = PROFESSIONAL;

    /** Ler uma consulta pelo identificador: médico e enfermeiro. */
    public static final String READ_APPOINTMENT = PROFESSIONAL;

    /** Remarcar a consulta ou trocar o médico: médico e enfermeiro. */
    public static final String RESCHEDULE_APPOINTMENT = PROFESSIONAL;

    /** Cancelar consulta: médico e enfermeiro. */
    public static final String CANCEL_APPOINTMENT = PROFESSIONAL;

    /** Registrar o atendimento (observações e REALIZADA): só o médico. */
    public static final String RECORD_ENCOUNTER = "hasRole('DOCTOR')";

    private Permissions() {
    }
}
