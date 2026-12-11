package br.com.fiap.hospital.agendamento.consulta;

import org.springframework.graphql.execution.ErrorType;

public class ErroConsulta extends RuntimeException {
    private final ErrorType tipo;

    private ErroConsulta(ErrorType tipo, String mensagem) {
        super(mensagem);
        this.tipo = tipo;
    }

    static ErroConsulta invalida(String mensagem) {
        return new ErroConsulta(ErrorType.BAD_REQUEST, mensagem);
    }

    static ErroConsulta ausente(String recurso) {
        return new ErroConsulta(ErrorType.NOT_FOUND, recurso + " não encontrado(a)");
    }

    public ErrorType tipo() {
        return tipo;
    }
}
