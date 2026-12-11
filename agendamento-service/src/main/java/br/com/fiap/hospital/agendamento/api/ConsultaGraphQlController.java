package br.com.fiap.hospital.agendamento.api;

import br.com.fiap.hospital.agendamento.consulta.AgendarConsultaInput;
import br.com.fiap.hospital.agendamento.consulta.AtualizarConsultaInput;
import br.com.fiap.hospital.agendamento.consulta.ConsultaService;
import br.com.fiap.hospital.agendamento.consulta.ConsultaView;
import java.util.UUID;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;

@Controller
public class ConsultaGraphQlController {
    private static final String PROFISSIONAL = "hasAnyRole('MEDICO','ENFERMEIRO')";
    private final ConsultaService consultas;

    public ConsultaGraphQlController(ConsultaService consultas) {
        this.consultas = consultas;
    }

    @QueryMapping
    @PreAuthorize("hasAnyRole('MEDICO','ENFERMEIRO','PACIENTE')")
    public ConsultaView consulta(@Argument UUID id, Authentication authentication) {
        UUID titular = null;
        if (authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_PACIENTE"))) {
            var jwt = (JwtAuthenticationToken) authentication;
            String pacienteId = jwt.getToken().getClaimAsString("pacienteId");
            try {
                titular = UUID.fromString(pacienteId);
            } catch (IllegalArgumentException | NullPointerException ex) {
                throw new AccessDeniedException("Token sem identificação válida de paciente");
            }
        }
        return consultas.buscar(id, titular);
    }

    @MutationMapping
    @PreAuthorize(PROFISSIONAL)
    public ConsultaView agendarConsulta(@Argument AgendarConsultaInput input, Authentication autor) {
        return consultas.agendar(input, autor.getName());
    }

    @MutationMapping
    @PreAuthorize(PROFISSIONAL)
    public ConsultaView atualizarConsulta(@Argument UUID id, @Argument AtualizarConsultaInput input) {
        return consultas.atualizar(id, input);
    }

    @MutationMapping
    @PreAuthorize(PROFISSIONAL)
    public ConsultaView cancelarConsulta(@Argument UUID id, @Argument String motivo, Authentication autor) {
        return consultas.cancelar(id, motivo, autor.getName());
    }

    @MutationMapping
    @PreAuthorize("hasRole('MEDICO')")
    public ConsultaView registrarAtendimento(@Argument UUID id, @Argument String observacoes, Authentication autor) {
        return consultas.registrarAtendimento(id, observacoes, autor.getName());
    }
}
