package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import br.com.fiap.hospital.agendamento.domain.exception.DadosInconsistentesException;

/**
 * Base dos erros REST do agendamento: tudo sai em {@code ProblemDetail} (RFC 9457), nunca com
 * rastro de pilha (constituição, Princípio VI; research R7).
 *
 * <p>Os erros do Spring MVC (rota inexistente, método não suportado, corpo ilegível) vêm de
 * {@link ResponseEntityExceptionHandler}. As exceções de negócio ganham o seu tratamento junto
 * com os casos de uso que as lançam (US2, F2, F3). As de segurança são devolvidas ao Spring
 * Security, para saírem como 401 ou 403 pelos handlers das cadeias, e não como 500.
 */
@RestControllerAdvice
public class ProblemDetailAdvice extends ResponseEntityExceptionHandler {

    static final String PREFIXO_DO_TIPO = "https://hospital.example/problemas/";

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailAdvice.class);

    /** Rota inexistente: 404 no formato do projeto, sem a frase interna do Spring. */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException excecao,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        tipificar(excecao.getBody(), "nao-encontrado", "Recurso não encontrado",
                "O recurso pedido não existe nesta API.");
        return super.handleNoResourceFoundException(excecao, cabecalhos, status, requisicao);
    }

    /** Método não suportado: 405, com o cabeçalho {@code Allow} que o Spring já preenche. */
    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException excecao,
            HttpHeaders cabecalhos, HttpStatusCode status, WebRequest requisicao) {
        tipificar(excecao.getBody(), "metodo-nao-permitido", "Método não permitido",
                "O método " + excecao.getMethod() + " não é aceito nesta rota.");
        return super.handleHttpRequestMethodNotSupported(excecao, cabecalhos, status, requisicao);
    }

    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void devolverAoSpringSecurity(RuntimeException excecao) {
        throw excecao;
    }

    /** Defeito de dado do servidor, não do pedido: 500, sem detalhe interno (research R5). */
    @ExceptionHandler(DadosInconsistentesException.class)
    ProblemDetail dadosInconsistentes(DadosInconsistentesException excecao) {
        LOG.error("Dados inconsistentes: {}", excecao.getMessage());
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "dados-inconsistentes", "Dados inconsistentes",
                "O cadastro deste usuário está incompleto. Procure o administrador.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception excecao) {
        LOG.error("Erro inesperado na API", excecao);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "erro-interno", "Erro interno",
                "Ocorreu um erro inesperado. Tente de novo mais tarde.");
    }

    private static void tipificar(ProblemDetail problema, String tipo, String titulo, String detalhe) {
        problema.setType(URI.create(PREFIXO_DO_TIPO + tipo));
        problema.setTitle(titulo);
        problema.setDetail(detalhe);
    }

    private static ProblemDetail problema(HttpStatus status, String tipo, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create(PREFIXO_DO_TIPO + tipo));
        problema.setTitle(titulo);
        return problema;
    }
}
