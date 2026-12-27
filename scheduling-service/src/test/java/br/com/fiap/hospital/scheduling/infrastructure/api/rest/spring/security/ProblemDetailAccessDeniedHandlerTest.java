package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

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
    void accessDeniedIsSentAs403ProblemDetail() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/appointments");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ProblemDetailAccessDeniedHandler().handle(request, response, new AccessDeniedException("perfil PATIENT"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(response.getHeader("WWW-Authenticate")).isNull();
        assertThat(response.getContentAsString())
                .contains("\"type\":\"https://hospital.example/problems/access-denied\"")
                .contains("\"status\":403")
                .contains("\"instance\":\"/api/v1/appointments\"")
                .doesNotContain("perfil PATIENT");
    }
}
