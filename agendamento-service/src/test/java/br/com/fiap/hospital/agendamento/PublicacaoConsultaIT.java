package br.com.fiap.hospital.agendamento;

import br.com.fiap.hospital.agendamento.consulta.AgendarConsultaInput;
import br.com.fiap.hospital.agendamento.consulta.ConsultaService;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@TestPropertySource(properties = "hospital.outbox.intervalo=PT1S")
class PublicacaoConsultaIT extends ConsultaGraphQlTestBase {
    @Autowired AmqpAdmin admin;
    @Autowired TopicExchange exchange;
    @Autowired RabbitTemplate rabbit;
    @Autowired ObjectMapper json;
    @Autowired ConsultaService consultas;
    @Autowired TransactionTemplate transacao;

    @Test
    void F2_CA6_eventoSemRotaPermanecePendenteEAtingeFilaAposReenvio() {
        UUID id = UUID.fromString(novaConsulta());
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                assertThat(db.sql("""
                        select tentativas from evento_publicado where consulta_id = ? and status = 'PENDENTE'
                        """).param(id).query(Integer.class).single()).isPositive());

        Queue fila = new Queue("sprint2.teste." + id, false, false, false);
        admin.declareQueue(fila);
        try {
            admin.declareBinding(BindingBuilder.bind(fila).to(exchange).with("consulta.agendada"));
            await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
                    assertThat(db.sql("select status from evento_publicado where consulta_id = ?")
                            .param(id).query(String.class).single()).isEqualTo("PUBLICADO"));
            var eventId = db.sql("select id from evento_publicado where consulta_id = ?").param(id).query(UUID.class).single();
            await().atMost(Duration.ofSeconds(15)).until(() -> {
                var mensagem = rabbit.receive(fila.getName());
                if (mensagem == null || !eventId.toString().equals(mensagem.getMessageProperties().getMessageId())) return false;
                var payload = json.readTree(mensagem.getBody());
                assertThat(payload.path("eventId").asString()).isEqualTo(eventId.toString());
                assertThat(payload.path("consultaId").asString()).isEqualTo(id.toString());
                assertThat(mensagem.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
                return true;
            });
        } finally {
            admin.deleteQueue(fila.getName());
        }
    }

    @Test
    void F2_CA7_rollbackNaoDeixaConsultaNemEvento() {
        var id = transacao.execute(tx -> {
            var criada = consultas.agendar(new AgendarConsultaInput(IdentidadeTeste.PACIENTE, IdentidadeTeste.MEDICO,
                    horario, null), "sprint2.ENFERMEIRO");
            tx.setRollbackOnly();
            return criada.id();
        });
        assertThat(db.sql("select count(*) from consulta where id = ?").param(id).query(Integer.class).single()).isZero();
        assertThat(db.sql("select count(*) from evento_publicado where consulta_id = ?")
                .param(id).query(Integer.class).single()).isZero();
    }
}
