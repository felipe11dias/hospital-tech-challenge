package br.com.fiap.hospital.scheduling.domain;

import br.com.fiap.hospital.scheduling.domain.exception.InvariantViolationException;

/**
 * Verificações de invariantes compartilhadas pelas entidades e objetos de valor. Toda violação é
 * uma {@link InvariantViolationException} (uma {@code IllegalArgumentException}): o dado nunca
 * chegou a existir no domínio, e a mensagem é escrita para quem enviou o dado.
 */
public final class Guard {

    private Guard() {
    }

    public static <T> T requireNonNull(T value, String message) {
        if (value == null) {
            throw new InvariantViolationException(message);
        }
        return value;
    }

    /** Recusa nulo e texto em branco; devolve o texto aparado. */
    public static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new InvariantViolationException(message);
        }
        return value.trim();
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new InvariantViolationException(message);
        }
    }

    /** Normaliza campos opcionais: espaços em branco viram ausência. */
    public static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
