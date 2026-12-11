package br.com.fiap.hospital.agendamento.evento;

import java.util.UUID;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Configuration
@EnableAsync
@EnableScheduling
class PublicadorPendencias {
    private final JdbcClient db;
    private final PublicacaoRabbit publicacao;

    PublicadorPendencias(JdbcClient db, PublicacaoRabbit publicacao) {
        this.db = db;
        this.publicacao = publicacao;
    }

    @Bean
    TopicExchange consultasExchange() {
        return new TopicExchange(PublicacaoRabbit.EXCHANGE, true, false);
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void aposCommit(CaixaDeSaida.Pendente evento) {
        publicacao.publicar(evento.id());
    }

    @Scheduled(fixedDelayString = "${hospital.outbox.intervalo:PT30S}",
               initialDelayString = "${hospital.outbox.intervalo:PT30S}")
    public void publicarPendentes() {
        db.sql("""
                select id from evento_publicado where status = 'PENDENTE'
                order by tentativas, ocorrido_em limit 50
                """).query(UUID.class).list().forEach(publicacao::publicar);
    }
}
