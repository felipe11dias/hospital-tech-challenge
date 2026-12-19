package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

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
 * {@code Basic realm="agendamento"} na rota do token. O {@code detail} nunca diz por que a
 * credencial foi recusada (ausente, expirada, adulterada, senha errada, usuário inexistente), para
 * não orientar quem tenta forjá-la (F1 FR-009); o motivo vai só para o log.
 */
public final class ProblemDetailAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailAuthenticationEntryPoint.class);

    private final String wwwAuthenticate;
    private final String tipo;
    private final String titulo;
    private final String detalhe;

    private ProblemDetailAuthenticationEntryPoint(String wwwAuthenticate, String tipo, String titulo, String detalhe) {
        this.wwwAuthenticate = wwwAuthenticate;
        this.tipo = tipo;
        this.titulo = titulo;
        this.detalhe = detalhe;
    }

    /** Cadeia JWT: token ausente, expirado, adulterado, de outra chave ou de outro emissor. */
    public static ProblemDetailAuthenticationEntryPoint bearer() {
        return new ProblemDetailAuthenticationEntryPoint("Bearer", "nao-autenticado", "Não autenticado",
                "É preciso um token válido para acessar este recurso.");
    }

    /** Rota do token: a resposta única de credenciais inválidas (F1 FR-009, CA4). */
    public static ProblemDetailAuthenticationEntryPoint basic(String realm) {
        return new ProblemDetailAuthenticationEntryPoint("Basic realm=\"" + realm + "\"", "credenciais-invalidas",
                "Credenciais inválidas", "Usuário ou senha inválidos.");
    }

    @Override
    public void commence(HttpServletRequest requisicao, HttpServletResponse resposta,
                         AuthenticationException motivo) throws IOException {
        LOG.debug("Acesso sem credencial válida a {} {}: {}", requisicao.getMethod(), requisicao.getRequestURI(),
                motivo.getMessage());
        resposta.setHeader(HttpHeaders.WWW_AUTHENTICATE, wwwAuthenticate);
        RespostaDeProblema.escrever(
                RespostaDeProblema.problema(HttpStatus.UNAUTHORIZED, tipo, titulo, detalhe, requisicao), resposta);
    }
}
