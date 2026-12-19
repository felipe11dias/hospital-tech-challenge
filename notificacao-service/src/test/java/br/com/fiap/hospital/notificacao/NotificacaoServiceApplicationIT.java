package br.com.fiap.hospital.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mongodb.MongoDBContainer;

/**
 * O serviço de notificações sobe com um MongoDB real (ADR-004). RabbitMQ e SMTP só conectam
 * quando usados, o que acontece a partir da Sprint 3.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class NotificacaoServiceApplicationIT {

    @Container
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:8");

    @Autowired
    MongoTemplate mongo;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry propriedades) {
        propriedades.add("spring.mongodb.uri", () -> MONGO.getReplicaSetUrl("notificacao"));
    }

    @Test
    void conversaComOMongoDb() {
        Document resposta = mongo.executeCommand(new Document("ping", 1));

        assertThat(resposta.get("ok", Number.class).intValue()).isEqualTo(1);
        assertThat(mongo.getDb().getName()).isEqualTo("notificacao");
    }
}
