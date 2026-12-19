package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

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

    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    void devolverAoSpringSecurity(RuntimeException excecao) {
        throw excecao;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail erroInesperado(Exception excecao) {
        LOG.error("Erro inesperado na API", excecao);
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocorreu um erro inesperado. Tente de novo mais tarde.");
        problema.setType(URI.create(PREFIXO_DO_TIPO + "erro-interno"));
        problema.setTitle("Erro interno");
        return problema;
    }
}
