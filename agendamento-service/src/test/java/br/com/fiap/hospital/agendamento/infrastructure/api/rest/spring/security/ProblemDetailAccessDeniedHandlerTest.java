package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

/**
 * Perfil sem permissão recebe 403 em {@code ProblemDetail}, e não 401: o token é válido, falta
 * autorização (F1 FR-008; complemento de CA11 e CA12; contracts/jwt-claims.md).
 */
class ProblemDetailAccessDeniedHandlerTest {

    @Test
    void acessoNegadoSaiComo403ProblemDetail() throws Exception {
        MockHttpServletRequest requisicao = new MockHttpServletRequest("POST", "/api/v1/consultas");
        MockHttpServletResponse resposta = new MockHttpServletResponse();

        new ProblemDetailAccessDeniedHandler().handle(requisicao, resposta, new AccessDeniedException("perfil PACIENTE"));

        assertThat(resposta.getStatus()).isEqualTo(403);
        assertThat(resposta.getContentType()).startsWith("application/problem+json");
        assertThat(resposta.getHeader("WWW-Authenticate")).isNull();
        assertThat(resposta.getContentAsString())
                .contains("\"type\":\"https://hospital.example/problemas/acesso-negado\"")
                .contains("\"status\":403")
                .contains("\"instance\":\"/api/v1/consultas\"")
                .doesNotContain("perfil PACIENTE");
    }
}
