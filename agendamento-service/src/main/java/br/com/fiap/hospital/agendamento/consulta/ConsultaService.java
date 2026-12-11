package br.com.fiap.hospital.agendamento.consulta;

import br.com.fiap.hospital.agendamento.evento.CaixaDeSaida;
import br.com.fiap.hospital.agendamento.evento.TipoEvento;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ConsultaService {
    private final EntityManager em;
    private final Cadastros cadastros;
    private final CaixaDeSaida eventos;

    public ConsultaService(EntityManager em, Cadastros cadastros, CaixaDeSaida eventos) {
        this.em = em;
        this.cadastros = cadastros;
        this.eventos = eventos;
    }

    public ConsultaView agendar(AgendarConsultaInput input, String login) {
        OffsetDateTime horario = horarioFuturo(input.dataHora());
        validarMotivo(input.motivo());
        cadastros.paciente(input.pacienteId());
        cadastros.medico(input.medicoId());
        Consulta consulta = new Consulta(input.pacienteId(), input.medicoId(), horario,
                input.motivo(), cadastros.usuario(login));
        em.persist(consulta);
        return concluir(consulta, TipoEvento.CONSULTA_AGENDADA);
    }

    @Transactional(readOnly = true)
    public ConsultaView buscar(UUID id, UUID titular) {
        Consulta consulta = obter(id);
        if (titular != null && !titular.equals(consulta.pacienteId)) {
            throw new AccessDeniedException("Consulta de outro paciente");
        }
        return view(consulta);
    }

    public ConsultaView atualizar(UUID id, AtualizarConsultaInput input) {
        Consulta consulta = editavel(id);
        if (input.medicoId() == null && input.dataHora() == null && input.motivo() == null) {
            throw ErroConsulta.invalida("Informe ao menos um campo para remarcação");
        }
        consulta.dataHora = horarioFuturo(input.dataHora() == null ? consulta.dataHora : input.dataHora());
        if (input.medicoId() != null) consulta.medicoId = cadastros.medico(input.medicoId()).id();
        if (input.motivo() != null) {
            validarMotivo(input.motivo());
            consulta.motivo = input.motivo();
        }
        consulta.marcarAlteracao();
        return concluir(consulta, TipoEvento.CONSULTA_REAGENDADA);
    }

    public ConsultaView cancelar(UUID id, String motivo, String login) {
        Consulta consulta = editavel(id);
        validarMotivo(motivo);
        consulta.status = "CANCELADA";
        consulta.canceladoEm = Instant.now();
        consulta.canceladoPorUsuarioId = cadastros.usuario(login);
        consulta.motivoCancelamento = motivo;
        consulta.marcarAlteracao();
        return concluir(consulta, TipoEvento.CONSULTA_CANCELADA);
    }

    public ConsultaView registrarAtendimento(UUID id, String observacoes, String login) {
        Consulta consulta = editavel(id);
        if (observacoes == null || observacoes.isBlank()) {
            throw ErroConsulta.invalida("observacoes são obrigatórias para registrar atendimento");
        }
        UUID medico = cadastros.medicoDoUsuario(login);
        consulta.status = "REALIZADA";
        consulta.marcarAlteracao();
        em.flush(); // Confere a versão antes de inserir o atendimento com chave compartilhada.
        em.persist(new Atendimento(id, medico, observacoes));
        return concluir(consulta, TipoEvento.CONSULTA_REALIZADA);
    }

    private Consulta editavel(UUID id) {
        Consulta consulta = obter(id);
        if (!"AGENDADA".equals(consulta.status)) {
            throw ErroConsulta.invalida("Consulta " + consulta.status + " não aceita alterações");
        }
        return consulta;
    }

    private Consulta obter(UUID id) {
        Consulta consulta = em.find(Consulta.class, id);
        if (consulta == null) throw ErroConsulta.ausente("Consulta");
        return consulta;
    }

    private OffsetDateTime horarioFuturo(OffsetDateTime horario) {
        OffsetDateTime normalizado = horario.truncatedTo(ChronoUnit.MICROS);
        if (!normalizado.toInstant().isAfter(Instant.now())) {
            throw ErroConsulta.invalida("dataHora deve ser futura");
        }
        return normalizado;
    }

    private void validarMotivo(String motivo) {
        if (motivo != null && motivo.codePointCount(0, motivo.length()) > 500) {
            throw ErroConsulta.invalida("motivo deve ter no máximo 500 caracteres");
        }
    }

    private ConsultaView concluir(Consulta consulta, TipoEvento tipo) {
        em.flush(); // O snapshot leva a versão confirmada pelo controle otimista.
        ConsultaView resultado = view(consulta);
        eventos.registrar(tipo, resultado);
        return resultado;
    }

    private ConsultaView view(Consulta c) {
        Atendimento atendimento = em.find(Atendimento.class, c.id);
        return new ConsultaView(c.id, cadastros.paciente(c.pacienteId), cadastros.medico(c.medicoId),
                c.dataHora, c.status, c.motivo, atendimento == null ? null : atendimento.observacoes,
                c.motivoCancelamento, cadastros.autor(c.registradoPorUsuarioId), c.versao);
    }
}
