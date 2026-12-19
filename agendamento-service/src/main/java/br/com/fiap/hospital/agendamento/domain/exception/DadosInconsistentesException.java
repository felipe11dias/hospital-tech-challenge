package br.com.fiap.hospital.agendamento.domain.exception;

/**
 * Um dado gravado viola uma regra que o banco não consegue garantir sozinho, como o usuário
 * PACIENTE sem cadastro de paciente (research R5). É defeito do servidor, não do pedido: a API o
 * responde com 500, sem detalhe interno, e o detalhe vai para o log.
 */
public class DadosInconsistentesException extends RuntimeException {

    public DadosInconsistentesException(String mensagem) {
        super(mensagem);
    }
}
