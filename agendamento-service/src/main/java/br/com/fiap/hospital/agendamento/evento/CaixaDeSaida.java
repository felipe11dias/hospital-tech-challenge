package br.com.fiap.hospital.agendamento.evento;

import br.com.fiap.hospital.agendamento.consulta.ConsultaView;
import java.sql.Timestamp;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class CaixaDeSaida {
    record Pendente(UUID id) {}

    private final JdbcClient db;
    private final ObjectMapper json;
    private final ApplicationEventPublisher eventos;

    public CaixaDeSaida(JdbcClient db, ObjectMapper json, ApplicationEventPublisher eventos) {
        this.db = db;
        this.json = json;
        this.eventos = eventos;
    }

    public void registrar(TipoEvento tipo, ConsultaView consulta) {
        var evento = ConsultaEvent.de(tipo, consulta);
        db.sql("""
                insert into evento_publicado(id, tipo, consulta_id, versao, payload, ocorrido_em)
                values (?, ?, ?, ?, cast(? as jsonb), ?)
                """).params(evento.eventId(), tipo.name(), consulta.id(), consulta.versao(),
                        json.writeValueAsString(evento), Timestamp.from(evento.ocorridoEm())).update();
        eventos.publishEvent(new Pendente(evento.eventId()));
    }
}
