package br.com.fiap.hospital.agendamento.infrastructure.api.rest.spring.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/**
 * A matriz de permissões do agendamento como regra, antes dos endpoints de F2 e F3 (research R11):
 * um alvo de teste anotado com as constantes de {@link Permissoes}, num contexto mínimo com
 * {@code @EnableMethodSecurity}, chamado com a autenticação que a cadeia JWT monta a partir do
 * claim {@code roles}. Cobre todas as linhas da matriz do agendamento (SC-002).
 */
@SpringJUnitConfig(PermissoesTest.Contexto.class)
class PermissoesTest {

    @Autowired
    AlvoDeTeste alvo;

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void F1_CA11_pacienteNaoPodeAgendar() {
        autenticarComo("PACIENTE");

        assertThatThrownBy(alvo::agendar).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void F1_CA12_enfermeiroNaoPodeRegistrarAtendimento() {
        autenticarComo("ENFERMEIRO");

        assertThatThrownBy(alvo::registrarAtendimento).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void F1_CA13_medicoPodeRegistrarAtendimento() {
        autenticarComo("MEDICO");

        assertThatCode(alvo::registrarAtendimento).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}: MEDICO={1}, ENFERMEIRO={2}, PACIENTE={3}")
    @MethodSource("matriz")
    void cadaLinhaDaMatrizDoAgendamento(String acao, boolean medico, boolean enfermeiro, boolean paciente,
                                        Consumer<AlvoDeTeste> operacao) {
        conferir("MEDICO", medico, operacao);
        conferir("ENFERMEIRO", enfermeiro, operacao);
        conferir("PACIENTE", paciente, operacao);
    }

    @Test
    void tokenSemRolesNaoPassaEmNenhumaOperacao() {
        autenticarComo();

        matriz().map(linha -> (Consumer<AlvoDeTeste>) linha.get()[4]).forEach(operacao ->
                assertThatThrownBy(() -> operacao.accept(alvo)).isInstanceOf(AccessDeniedException.class));
    }

    static Stream<Arguments> matriz() {
        return Stream.of(
                Arguments.of("Agendar consulta", true, true, false, (Consumer<AlvoDeTeste>) AlvoDeTeste::agendar),
                Arguments.of("Ler uma consulta", true, true, false, (Consumer<AlvoDeTeste>) AlvoDeTeste::lerConsulta),
                Arguments.of("Remarcar consulta", true, true, false, (Consumer<AlvoDeTeste>) AlvoDeTeste::remarcar),
                Arguments.of("Cancelar consulta", true, true, false, (Consumer<AlvoDeTeste>) AlvoDeTeste::cancelar),
                Arguments.of("Registrar atendimento", true, false, false,
                        (Consumer<AlvoDeTeste>) AlvoDeTeste::registrarAtendimento));
    }

    private void conferir(String perfil, boolean permitido, Consumer<AlvoDeTeste> operacao) {
        autenticarComo(perfil);
        if (permitido) {
            assertThatCode(() -> operacao.accept(alvo)).as(perfil).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> operacao.accept(alvo)).as(perfil).isInstanceOf(AccessDeniedException.class);
        }
        SecurityContextHolder.clearContext();
    }

    /** A autenticação que a cadeia JWT monta: claim roles sem prefixo, authorities pelo conversor. */
    private static void autenticarComo(String... perfis) {
        Jwt token = Jwt.withTokenValue("token-de-teste")
                .header("alg", "RS256")
                .subject("usuario-de-teste")
                .claim("roles", List.of(perfis))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(token, new RolesClaimAuthoritiesConverter().convert(token)));
    }

    /** Alvo de teste com uma operação por linha da matriz; não é endpoint (research R11). */
    static class AlvoDeTeste {

        @PreAuthorize(Permissoes.AGENDAR)
        public void agendar() {
        }

        @PreAuthorize(Permissoes.LER_CONSULTA)
        public void lerConsulta() {
        }

        @PreAuthorize(Permissoes.REMARCAR)
        public void remarcar() {
        }

        @PreAuthorize(Permissoes.CANCELAR)
        public void cancelar() {
        }

        @PreAuthorize(Permissoes.REGISTRAR_ATENDIMENTO)
        public void registrarAtendimento() {
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class Contexto {

        @Bean
        AlvoDeTeste alvoDeTeste() {
            return new AlvoDeTeste();
        }
    }
}
