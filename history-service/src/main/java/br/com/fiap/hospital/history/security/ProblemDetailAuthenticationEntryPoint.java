package br.com.fiap.hospital.history.security;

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
 * A resposta 401 do histórico, em {@code ProblemDetail}, com {@code WWW-Authenticate: Bearer}
 * (contracts/jwt-claims.md; research R7). Cópia da do agendamento, sem a variante Basic: o
 * histórico não recebe senha. O {@code detail} nunca diz por que o token foi recusado (ausente,
 * expirado, adulterado, de outra chave), para não orientar quem tenta forjá-lo; o motivo vai só
 * para o log.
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

    /** Token ausente, expirado, adulterado, de outra chave ou de outro emissor. */
    public static ProblemDetailAuthenticationEntryPoint bearer() {
        return new ProblemDetailAuthenticationEntryPoint("Bearer", "unauthenticated", "Não autenticado",
                "É preciso um token válido para acessar este recurso.");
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
