package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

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
final class RespostaDeProblema {

    static final String PREFIXO_DO_TIPO = "https://hospital.example/problemas/";

    private static final JacksonJsonHttpMessageConverter CONVERSOR = new JacksonJsonHttpMessageConverter();

    private RespostaDeProblema() {
    }

    static ProblemDetail problema(HttpStatus status, String tipo, String titulo, String detalhe,
                                  HttpServletRequest requisicao) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setType(URI.create(PREFIXO_DO_TIPO + tipo));
        problema.setTitle(titulo);
        problema.setInstance(URI.create(requisicao.getRequestURI()));
        return problema;
    }

    static void escrever(ProblemDetail problema, HttpServletResponse resposta) throws IOException {
        resposta.setStatus(problema.getStatus());
        try (ServletServerHttpResponse saida = new ServletServerHttpResponse(resposta)) {
            CONVERSOR.write(problema, MediaType.APPLICATION_PROBLEM_JSON, saida);
        }
    }
}
