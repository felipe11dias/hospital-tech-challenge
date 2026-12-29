package br.com.fiap.hospital.scheduling.domain.exception;

public final class AppointmentException extends DomainException {
    public enum Kind { INVALID, NOT_FOUND, CONFLICT, STALE, TRANSITION, REQUIRED }

    private final Kind kind;

    public AppointmentException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
