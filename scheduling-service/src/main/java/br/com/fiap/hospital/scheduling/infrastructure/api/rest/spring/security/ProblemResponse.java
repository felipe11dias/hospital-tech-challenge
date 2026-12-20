package br.com.fiap.hospital.scheduling.infrastructure.api.rest.spring.security;

import java.io.IOException;
import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.http.server.ServletServerHttpResponse;

/**
 * Escreve um {@link ProblemDetail} (RFC 9457) direto na resposta, para os erros que o Spring
 * Security produz antes de existir um controller (research R7).
 */
final class ProblemResponse {

    static final String TYPE_PREFIX = "https://hospital.example/problems/";

    private static final JacksonJsonHttpMessageConverter CONVERTER = new JacksonJsonHttpMessageConverter();

    private ProblemResponse() {
    }

    static ProblemDetail problem(HttpStatus status, String type, String title, String detail,
                                  HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(TYPE_PREFIX + type));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    static void write(ProblemDetail problem, HttpServletResponse response) throws IOException {
        response.setStatus(problem.getStatus());
        try (ServletServerHttpResponse output = new ServletServerHttpResponse(response)) {
            CONVERTER.write(problem, MediaType.APPLICATION_PROBLEM_JSON, output);
        }
    }
}
