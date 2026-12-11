package br.com.fiap.hospital.agendamento.evento;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class PublicacaoRabbit {
    static final String EXCHANGE = "hospital.consultas";
    private static final Logger log = LoggerFactory.getLogger(PublicacaoRabbit.class);
    private final JdbcClient db;
    private final RabbitTemplate rabbit;

    PublicacaoRabbit(JdbcClient db, RabbitTemplate rabbit) {
        this.db = db;
        this.rabbit = rabbit;
    }

    record Mensagem(UUID consultaId, TipoEvento tipo, byte[] corpo) {}

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publicar(UUID id) {
        var pendente = db.sql("""
                select consulta_id, tipo, convert_to(payload::text, 'UTF8') as corpo
                from evento_publicado where id = ? and status = 'PENDENTE'
                for update skip locked
                """).param(id).query(Mensagem.class).optional();
        if (pendente.isEmpty()) return;

        var mensagem = pendente.get();
        try (var evento = MDC.putCloseable("eventId", id.toString());
             var consulta = MDC.putCloseable("consultaId", mensagem.consultaId().toString())) {
            var confirmacao = new CorrelationData(id.toString());
            var amqp = MessageBuilder.withBody(mensagem.corpo()).setMessageId(id.toString())
                    .setContentType("application/json").setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
            boolean entregue = false;
            try {
                rabbit.send(EXCHANGE, mensagem.tipo().routingKey, amqp, confirmacao);
                entregue = confirmacao.getFuture().get(5, TimeUnit.SECONDS).ack()
                        && confirmacao.getReturned() == null;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                log.warn("Publicação sem confirmação do broker ({})", ex.getClass().getSimpleName());
            }
            if (entregue) {
                db.sql("""
                        update evento_publicado set status = 'PUBLICADO', publicado_em = now(),
                            tentativas = tentativas + 1 where id = ?
                        """).param(id).update();
            } else {
                db.sql("update evento_publicado set tentativas = tentativas + 1 where id = ?")
                        .param(id).update();
                log.warn("Evento pendente para reenvio");
            }
        }
    }
}
