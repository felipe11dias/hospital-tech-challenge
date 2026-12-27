# Notificações — camadas, sem API de negócio

[← Índice](README.md) · Decisões: [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md),
[ADR-010](../adr/ADR-010-consumidores-idempotentes.md),
[ADR-014](../adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md),
[ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) ·
Spec: [F4](../../specs/004-notificacao/spec.md) · Modelo: [`db/notificacao-mongodb.md`](../db/notificacao-mongodb.md)

## 1. O que as aulas ensinam

- **Fase 3, Mensageria, [Aulas 1](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf),
  [4](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-04-introducao-ao-rabbitmq.pdf) e [5](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf)**
  — produtor e consumidor desacoplados (Aula 1, p. 5–9); filas duráveis (Aula 4, p. 7); exchange
  do tipo *topic* e bindings por padrão de routing key, confirmação e rejeição (Aula 5, p. 8);
  fila de mensagens mortas (p. 9).
- **Fase 3, Resiliência, [Aula 2](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-02-padroes-de-resiliencia.pdf) e
  [Aula 3](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-03-implementacao-de-resiliencia-em-java.pdf)** — circuit breaker (Aula 2,
  p. 7), timeout (p. 10) e a combinação dos padrões (p. 12); Resilience4j com janela deslizante
  (Aula 3, p. 6–13), aplicados ao envio de e-mail.
- **Fase 3, [Arquitetura Distribuída, Aula 1](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf)**
  — banco por microsserviço (p. 17) e circuit breaker (p. 19).
- **Fase 3, [Monitoramento, Aula 4](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-04-monitoramento-e-escalabilidade.pdf)** —
  métricas centralizadas (p. 8) e Prometheus (p. 12).
- **Fase 2, [Modelagem, Aula 4](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-04-modelagem-para-nosql.pdf)** (p. 4–7) e
  **[Spring Data, Aula 4](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf)** (p. 8–15) —
  documentos, `MongoRepository`, `@Document` e índices.
- **Fase 1, [Spring MVC, Aula 4](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-04-desenvolvimento-de-apis-restful-com-spring-mvc.pdf)**
  (p. 4) — a mesma separação `service` → `repository` do projeto de referência
  [`fase-01/camadas`](../referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/).

## 2. O que os autores dizem

- **Hohpe e Woolf, *Enterprise Integration Patterns***: *Idempotent Receiver*, *Dead Letter
  Channel*, *Guaranteed Delivery*.
- **Nygard, *Release It!***: circuit breaker e *bulkhead* para que a queda de uma dependência (o
  SMTP) não derrube o serviço.

## 3. Como o serviço implementa

```text
br.com.fiap.hospital.notification
├── messaging    AppointmentAnnouncementListener (@RabbitListener) — delega ao service
├── scheduler    ReminderScheduler (@Scheduled, 1 min) — delega ao service
├── service      NotificationService (anúncio → notificações), DispatchService (reserva e envia)
├── repository   NotificationRepository, ProcessedEventRepository (Spring Data MongoDB)
├── document     Notification, ProcessedEvent (@Document)
├── mail         EmailSender (JavaMailSender + Resilience4j) e o texto de cada tipo
├── dto          AppointmentAnnouncement (contrato duplicado, Princípio IV)
├── migration    changelogs Mongock: $jsonSchema, índices, TTL
└── config       RabbitConfig (fila, binding, DLQ, retry), MongoConfig
```

### Fluxo: anúncio recebido

```text
notification.appointments → AppointmentAnnouncementListener
  → NotificationService.process(announcement)
      processed_event já tem o eventId → ignora (F4 FR-008)
      AGENDADA/REAGENDADA → grava CONFIRMACAO/ALTERACAO e upsert do REMINDER_24H (F4 FR-002, FR-003)
      CANCELLED → cancela o lembrete, grava CANCELLATION (F4 FR-005)
      COMPLETED → só marca processado (F4 FR-014)
      grava processed_event
  → DispatchService.sendPendingForAppointment()      aviso imediato, com as garantias do lembrete
  falha após 3 tentativas → notification.appointments.dlq (F4 FR-009, FR-010)
```

### Fluxo: lembrete vencido

```text
ReminderScheduler (a cada minuto)
  → DispatchService.sendDue()
      findOneAndUpdate PENDING → SENDING   reserva atômica (F4 FR-007)
      EmailSender.send                     Resilience4j; SMTP fora → volta a PENDING com motivo (F4 FR-012)
      SENT
```

## 4. Padrões adotados e por quê

| Padrão | Onde | Problema que resolve |
| --- | --- | --- |
| Camadas | todos os pacotes | Garantias moram no banco e no broker, não em invariantes |
| Receptor idempotente | `processed_event` com `_id` = `eventId` | Entrega repetida não repete e-mail |
| Reserva atômica | `findOneAndUpdate` | Dois ciclos não enviam a mesma notificação |
| Canal de mensagens mortas | DLX + DLQ | Mensagem venenosa não trava a fila |
| Circuit breaker e retry | `mail` | SMTP fora não derruba o serviço |
| Gravar antes de enviar | `NotificationService` → `DispatchService` | O aviso imediato tem reenvio e motivo de falha |

## 5. Desvios conscientes

- **MongoDB em vez de PostgreSQL** — o único banco não relacional do projeto: documentos sem
  junção, idempotência na chave e TTL nativo ([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)).
- **Nenhum endpoint de negócio** — só o Actuator; a referência é uma API.
- **`mail` como pacote próprio** e não dentro de `service` — isola a única dependência externa
  instável e é o que o circuit breaker protege.

## 6. Como o build verifica

- `ArchitectureTest` (12 regras, já em `mvn verify`): `messaging` e `scheduler` → `service` → `repository` e `mail`; `messaging`,
  `scheduler` e `mail` não acessam `repository`; `document` não depende de outro pacote do
  projeto; `repository` só interfaces; `@Transactional` não é usado (MongoDB sem transação
  multi-documento neste serviço); AMQP só em `messaging` e `config`; e-mail e Resilience4j só em
  `mail`; Mongock só em `migration`; `@Scheduled` só em `scheduler`; sem ciclos entre pacotes.
- Testcontainers RabbitMQ e MongoDB com Awaitility: consumo, duplicado ignorado, malformado na
  DLQ, paciente sem e-mail em `NO_RECIPIENT`, lembrete enviado uma vez.
- Teste de unidade do cálculo de `sendAt` (24 h antes, ou agora se faltar menos).
