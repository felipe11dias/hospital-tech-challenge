package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring;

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

import br.com.fiap.hospital.scheduling.domain.exception.InconsistentDataException;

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

    static final String TYPE_PREFIX = "https://hospital.example/problems/";

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailAdvice.class);

    /** Rota inexistente: 404 no formato do projeto, sem a frase interna do Spring. */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        classify(exception.getBody(), "not-found", "Recurso não encontrado",
                "O recurso pedido não existe nesta API.");
        return super.handleNoResourceFoundException(exception, headers, status, request);
    }

    /** Método não suportado: 405, com o cabeçalho {@code Allow} que o Spring já preenche. */
    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        classify(exception.getBody(), "method-not-allowed", "Método não permitido",
                "O método " + exception.getMethod() + " não é aceito nesta rota.");
        return super.handleHttpRequestMethodNotSupported(exception, headers, status, request);
    }

    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void rethrowToSpringSecurity(RuntimeException exception) {
        throw exception;
    }

    /** Defeito de dado do servidor, não do pedido: 500, sem detalhe interno (research R5). */
    @ExceptionHandler(InconsistentDataException.class)
    ProblemDetail inconsistentData(InconsistentDataException exception) {
        LOG.error("Dados inconsistentes: {}", exception.getMessage());
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "inconsistent-data", "Dados inconsistentes",
                "O cadastro deste usuário está incompleto. Procure o administrador.");
    }

    @ExceptionHandler(br.com.fiap.hospital.scheduling.domain.exception.AppointmentException.class)
    ProblemDetail appointment(br.com.fiap.hospital.scheduling.domain.exception.AppointmentException error) {
        String detail = error.getMessage();
        return switch (error.kind()) {
            case INVALID -> problem(HttpStatus.BAD_REQUEST, "validation", "Dados inválidos", detail);
            case NOT_FOUND -> problem(HttpStatus.NOT_FOUND, "not-found", "Recurso não encontrado", detail);
            case CONFLICT -> problem(HttpStatus.CONFLICT, "schedule-conflict", "Conflito de agenda", detail);
            case STALE -> problem(HttpStatus.PRECONDITION_FAILED, "stale-version", "Versão desatualizada", detail);
            case TRANSITION -> problem(HttpStatus.UNPROCESSABLE_CONTENT, "invalid-transition", "Transição inválida", detail);
            case REQUIRED -> problem(HttpStatus.PRECONDITION_REQUIRED, "version-required", "Versão obrigatória", detail);
        };
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpectedError(Exception exception) {
        LOG.error("Erro inesperado na API", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error", "Erro interno",
                "Ocorreu um erro inesperado. Tente de novo mais tarde.");
    }

    private static void classify(ProblemDetail problem, String type, String title, String detail) {
        problem.setType(URI.create(TYPE_PREFIX + type));
        problem.setTitle(title);
        problem.setDetail(detail);
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(TYPE_PREFIX + type));
        problem.setTitle(title);
        return problem;
    }
}
