package br.com.fiap.hospital.scheduling.domain.exception;

/**
 * Um dado gravado viola uma regra que o banco não consegue garantir sozinho, como o usuário
 * PATIENT sem cadastro de paciente (research R5). É defeito do servidor, não do pedido: a API o
 * responde com 500, sem detalhe interno, e o detalhe vai para o log.
 */
public class InconsistentDataException extends RuntimeException {

    public InconsistentDataException(String message) {
        super(message);
    }
}
