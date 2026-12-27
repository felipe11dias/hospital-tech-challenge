package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * A resposta 403 em {@code ProblemDetail}: o token é válido, mas o perfil não permite a operação
 * (contracts/jwt-claims.md; F1 CA11, CA12).
 */
public final class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailAccessDeniedHandler.class);

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException reason) throws IOException {
        LOG.debug("Acesso negado a {} {}: {}", request.getMethod(), request.getRequestURI(), reason.getMessage());
        ProblemResponse.write(ProblemResponse.problem(HttpStatus.FORBIDDEN, "access-denied",
                "Acesso negado", "O seu perfil não permite esta operação.", request), response);
    }
}
