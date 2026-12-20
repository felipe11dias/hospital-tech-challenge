package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/**
 * A resposta 401 das duas cadeias, em {@code ProblemDetail} (contracts/jwt-claims.md; research R6, R7).
 *
 * <p>Cada cadeia tem o seu {@code WWW-Authenticate}: {@code Bearer} na cadeia JWT e
 * {@code Basic realm="scheduling"} na rota do token. O {@code detail} nunca diz por que a
 * credencial foi recusada (ausente, expirada, adulterada, senha errada, usuário inexistente), para
 * não orientar quem tenta forjá-la (F1 FR-009); o motivo vai só para o log.
 */
public final class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailAuthenticationEntryPoint.class);

    private final String wwwAuthenticate;
    private final String type;
    private final String title;
    private final String detail;

    private ProblemDetailAuthenticationEntryPoint(String wwwAuthenticate, String type, String title, String detail) {
        this.wwwAuthenticate = wwwAuthenticate;
        this.type = type;
        this.title = title;
        this.detail = detail;
    }

    /** Cadeia JWT: token ausente, expirado, adulterado, de outra chave ou de outro emissor. */
    public static ProblemDetailAuthenticationEntryPoint bearer() {
        return new ProblemDetailAuthenticationEntryPoint("Bearer", "unauthenticated", "Não autenticado",
                "É preciso um token válido para acessar este recurso.");
    }

    /** Rota do token: a resposta única de credenciais inválidas (F1 FR-009, CA4). */
    public static ProblemDetailAuthenticationEntryPoint basic(String realm) {
        return new ProblemDetailAuthenticationEntryPoint("Basic realm=\"" + realm + "\"", "invalid-credentials",
                "Credenciais inválidas", "Usuário ou senha inválidos.");
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException reason) throws IOException {
        LOG.debug("Acesso sem credencial válida a {} {}: {}", request.getMethod(), request.getRequestURI(),
                reason.getMessage());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, wwwAuthenticate);
        ProblemResponse.write(
                ProblemResponse.problem(HttpStatus.UNAUTHORIZED, type, title, detail, request), response);
    }
}
