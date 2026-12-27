package br.com.fiap.hospital.scheduling.domain.exception;

/**
 * Violação de invariante de entidade ou objeto de valor: o dado nunca chegou a existir no domínio.
 * Lançada pelo {@code Guard}.
 *
 * <p>Estende {@link IllegalArgumentException}, porque é isso que ela é. Existe como tipo próprio
 * para a infraestrutura distinguir a mensagem escrita para quem enviou o dado de uma
 * {@code IllegalArgumentException} qualquer, vinda de biblioteca, que carrega detalhe interno.
 */
public class InvariantViolationException extends IllegalArgumentException {

    public InvariantViolationException(String message) {
        super(message);
    }
}
