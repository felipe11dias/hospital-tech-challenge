# DAS — Serviço de notificações

**DAS · Documento de Arquitetura de Software · `notification-service`**

Como cada anúncio de consulta vira um aviso por e-mail ao paciente, enviado uma vez só, mesmo com
mensagem repetida, servidor de e-mail fora do ar ou mais de uma instância do serviço.

| Campo | Valor |
|---|---|
| **Autor** | Felipe Dias Mac Dowell |
| **Versão** | 1.1 — situação ao fim da Sprint 1, 19/12/2026 |
| **Sistema** | `notification-service`, um dos três serviços do [sistema hospitalar](DAS-sistema-distribuido.md) |
| **Escopo** | O consumo dos anúncios pelo RabbitMQ, a gravação das notificações no MongoDB, o envio imediato e o lembrete de 24 horas, o tratamento de falhas (retry, DLQ, circuit breaker) e o banco do serviço. A produção dos anúncios está no [DAS do agendamento](DAS-agendamento.md). |
| **Situação** | Em construção — o serviço sobe no compose com o seu MongoDB (Sprint 1); consumo, coleções e envio na Sprint 3. |

**Legenda da situação.** O documento usa só dois status, nas tabelas e nos diagramas:

- 🟢 **existe** — já está no repositório e funciona hoje.
- 🔵 **planejado** — ainda vai ser feito.

Quando algo já existe mas vai ganhar uma parte nova, a situação mostra os dois, cada um com a sua cor:
🟢 existe · 🔵 planejado: _a parte nova_.

## Resumo para o arquiteto

| Tema | Decisão |
|---|---|
| Papel | Avisa o paciente: confirmação imediata e lembrete de 24 h; sem API de negócio ([ADR-004](../adr/ADR-004-camadas-no-notificacoes.md)). |
| Arquitetura | Camadas: duas entradas (listener RabbitMQ e agendador de 1 min) → `service` → `repository` e `mail`. |
| Garantias | Grava antes de enviar; `_id` derivado do anúncio (idempotência, [ADR-010](../adr/ADR-010-consumidores-idempotentes.md)); reserva atômica `SENDING`; um lembrete pendente por consulta. |
| Falhas | 3 tentativas por mensagem e depois DLQ; SMTP com timeout, retry e circuit breaker; `FAILED` depois de 3 tentativas de envio ([seção 2](#2-visão-arquitetural)). |
| Prova em build | 12 regras ArchUnit (`ArchitectureTest`). |
| Em aberto | Volume de envios e limite do SMTP real: a definir com stakeholders. Compatibilidade do Mongock com o Spring Data da geração 4 (risco na [seção 7](#7-riscos-e-pontos-de-atenção)). |

## Sumário

- [Resumo para o arquiteto](#resumo-para-o-arquiteto)
- [1. Visão geral](#1-visão-geral)
- [2. Visão arquitetural](#2-visão-arquitetural)
  - [2.1 Lugar no sistema](#21-lugar-no-sistema)
  - [2.2 Componentes (C4 nível 3)](#22-componentes-c4-nível-3)
  - [2.3 Sequência: anúncio recebido](#23-sequência-anúncio-recebido)
  - [2.4 Sequência: lembrete vencido](#24-sequência-lembrete-vencido)
  - [2.5 Estados de uma notificação](#25-estados-de-uma-notificação)
  - [2.6 Mecanismos de falha](#26-mecanismos-de-falha)
- [3. Mensageria e nomes](#3-mensageria-e-nomes)
- [4. Atributos de qualidade](#4-atributos-de-qualidade)
- [5. Persistência](#5-persistência)
- [6. Situação da implementação](#6-situação-da-implementação)
- [7. Riscos e pontos de atenção](#7-riscos-e-pontos-de-atenção)
- [8. Governança e referências](#8-governança-e-referências)
- [9. Histórico](#9-histórico)

---

## 1. Visão geral

O enunciado pede que o paciente seja avisado quando uma consulta for criada ou editada, e lembrado
antes dela. O serviço de notificações faz isso sem que o agendamento saiba que ele existe: consome os
anúncios, grava cada aviso como documento e envia por e-mail
([F4](../../specs/004-notificacao/spec.md)). Ele não tem API de negócio, só o Actuator, e é
organizado em **camadas**: as garantias dele moram no banco e no broker, não em invariantes de
domínio ([ADR-004](../adr/ADR-004-camadas-no-notificacoes.md)).

Os anúncios chegam pelo **RabbitMQ** porque cada aviso é uma tarefa: precisa de confirmação por
mensagem, de novas tentativas que não bloqueiem as outras mensagens e de uma fila de mensagens mortas
([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)).

### Escopo

**Dentro do escopo**

- Confirmação ao agendar, aviso de alteração ao remarcar, aviso de cancelamento ao cancelar.
- Lembrete 24 horas antes da consulta (ou na hora, se faltar menos de 24 horas), um só por consulta.
- Envio no máximo uma vez por notificação, com qualquer número de instâncias.
- Idempotência por `eventId`, retry, DLQ e circuit breaker no envio.
- Paciente sem e-mail registrado como `NO_RECIPIENT`, sem tratar como falha.

**Fora do escopo**

- SMS, push ou qualquer canal além do e-mail (o campo `channel` existe, mas só vale `EMAIL`).
- E-mail ao médico ou ao enfermeiro.
- Aviso de consulta realizada: o anúncio é só marcado como processado ([F4 FR-014](../../specs/004-notificacao/spec.md)).
- Consulta às notificações por API.

### O que cada anúncio produz

| Anúncio | Notificações gravadas | E-mail imediato | Lembrete |
|---|---|---|---|
| `APPOINTMENT_SCHEDULED` | `CONFIRMATION` e `REMINDER_24H` | confirmação | criado, para 24 h antes |
| `APPOINTMENT_RESCHEDULED` | `CHANGE` e `REMINDER_24H` | alteração | o pendente é atualizado para a nova data |
| `APPOINTMENT_CANCELLED` | `CANCELLATION` | cancelamento | o pendente vira `CANCELLED` |
| `APPOINTMENT_COMPLETED` | nenhuma | nenhum | nenhum |

---

## 2. Visão arquitetural

### 2.1 Lugar no sistema

```mermaid
flowchart LR
  mq{{"RabbitMQ · exchange hospital.appointments<br/>fila notification.appointments (appointment.*)"}}
  dlq{{"notification.appointments.dlq"}}
  no["notification-service :8082"]
  db[("db-notification · MongoDB :27017")]
  smtp["SMTP · Mailpit :1025 / :8025"]
  pac([Paciente])
  mq -- "AMQP, ack manual" --> no
  no -. "após 3 falhas ou malformada" .-> dlq
  no -- "MongoDB" --> db
  no -- "SMTP" --> smtp
  smtp -. "caixa de entrada" .-> pac
```

_Figura 1 — Uma entrada (a fila), um banco e uma dependência externa instável (o SMTP)._

### 2.2 Componentes (C4 nível 3)

Fonte editável: [`docs/c4/componentes-notificacoes.drawio`](../c4/componentes-notificacoes.drawio).
Detalhe dos pacotes, fluxos e regras ArchUnit: [`docs/arquitetura/notificacao-camadas.md`](../arquitetura/notificacao-camadas.md).

```mermaid
flowchart TB
  subgraph ENT["Entrada — messaging, scheduler"]
    lis["AppointmentAnnouncementListener<br/>@RabbitListener"]
    sch["ReminderScheduler<br/>@Scheduled, 1 min"]
  end
  subgraph SERV["Serviço — service"]
    ns["NotificationService"]
    es["DispatchService"]
  end
  subgraph PERS["Persistência e saída — repository, document, mail"]
    rep["NotificationRepository<br/>ProcessedEventRepository"]
    mail["EmailSender<br/>JavaMailSender + Resilience4j"]
  end
  lis --> ns
  sch --> es
  ns --> rep
  ns -- "aviso imediato" --> es
  es --> rep
  es --> mail
```

_Figura 2 — As entradas só falam com os serviços; só os serviços tocam o repositório e o envio._

| Componente | Camada | Papel | Situação |
|---|---|---|---|
| `AppointmentAnnouncementListener` | entrada | Consome `notification.appointments`, ack manual; delega. | 🔵 planejado |
| `ReminderScheduler` | entrada | A cada minuto, pede o envio dos vencidos. | 🔵 planejado |
| `NotificationService` | serviço | Anúncio → notificações; ignora `eventId` repetido; grava antes de enviar. | 🔵 planejado |
| `DispatchService` | serviço | Reserva atômica (`PENDING → SENDING`) e envio; atualiza o estado. | 🔵 planejado |
| `NotificationRepository`, `ProcessedEventRepository` | persistência | Spring Data MongoDB. | 🔵 planejado |
| `Notificacao`, `ProcessedEvent` | persistência | `@Document`, validados por `$jsonSchema`. | 🔵 planejado |
| `EmailSender` | saída | `JavaMailSender` com retry e circuit breaker (Resilience4j); texto de cada tipo. | 🔵 planejado |
| Changelogs Mongock | migração | Validadores, índices e TTL. | 🔵 planejado |
| `RabbitConfig` | config | Exchange, fila, binding, DLX, DLQ e retry do listener, como `@Bean`. | 🔵 planejado |

### 2.3 Sequência: anúncio recebido

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant MQ as RabbitMQ<br/>notification.appointments
    participant L as AppointmentAnnouncementListener
    participant N as NotificationService
    participant DB as MongoDB
    participant E as DispatchService
    participant SM as SMTP

    rect rgba(43, 108, 176, 0.12)
        Note over MQ,SM: PLANEJADO
        MQ->>L: 1. anúncio appointment.scheduled
        L->>N: 2. processar(anuncio)
        N->>DB: 3. processed_event tem o eventId?
        alt já processado
            N-->>L: ignora
        else novo
            N->>DB: 4. grava CONFIRMATION (_id = eventId:CONFIRMATION)
            N->>DB: 5. upsert do REMINDER_24H (sendAt = 24 h antes)
            N->>DB: 6. grava processed_event
            N->>E: 7. envia os pendentes desta consulta
            E->>DB: 8. reserva PENDING → SENDING
            E->>SM: 9. e-mail de confirmação
            E->>DB: 10. SENT
        end
        L->>MQ: 11. ack
        alt exceção no processamento
            L->>L: até 3 tentativas com espera crescente
            L->>MQ: rejeita sem reenfileirar → DLQ
        end
    end
```

_Figura 3 — A confirmação é gravada antes de ser enviada: se o SMTP falhar no passo 9, ela fica
`PENDING` com o motivo e a varredura do minuto tenta de novo ([F4 FR-002, FR-012](../../specs/004-notificacao/spec.md))._

- **Dupla proteção contra repetição.** `processed_event` com `_id` = `eventId`, e o `_id` de cada
  notificação = `eventId:type`. Mesmo que o passo 6 falhe depois do 4, a reentrega não duplica a
  confirmação ([ADR-010](../adr/ADR-010-consumidores-idempotentes.md)).
- **Falha no SMTP não é falha da mensagem.** O ack acontece mesmo que o e-mail não tenha saído: a
  notificação já está gravada e será reenviada pela varredura. Só erro de processamento (banco fora,
  anúncio malformado) leva ao retry da mensagem e à DLQ.

### 2.4 Sequência: lembrete vencido

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant S as ReminderScheduler
    participant E as DispatchService
    participant DB as MongoDB
    participant M as EmailSender
    participant SM as SMTP

    rect rgba(43, 108, 176, 0.12)
        Note over S,SM: PLANEJADO
        S->>E: 1. a cada minuto: sendDue()
        loop enquanto houver vencido
            E->>DB: 2. findOneAndUpdate {PENDING, sendAt ≤ agora}<br/>→ SENDING, tentativas + 1
            E->>M: 3. enviar
            M->>SM: 4. SMTP (retry, circuit breaker)
            alt enviado
                E->>DB: 5. SENT, sentAt
            else SMTP fora
                E->>DB: volta a PENDING com failureReason
            end
        end
    end
```

_Figura 4 — A reserva é atômica num documento só: duas instâncias nunca pegam a mesma notificação
([F4 FR-007](../../specs/004-notificacao/spec.md))._

### 2.5 Estados de uma notificação

| Estado | Quando | Próximo |
|---|---|---|
| `PENDING` | Gravada a partir do anúncio, ou devolvida depois de uma falha de envio. | `SENDING`, `CANCELLED` |
| `SENDING` | Reservada pela varredura ou pelo envio imediato. | `SENT`, `PENDING`, `FAILED` |
| `SENT` | E-mail aceito pelo servidor SMTP. | — |
| `CANCELLED` | Lembrete de consulta cancelada (só a partir de `PENDING`). | — |
| `NO_RECIPIENT` | Paciente sem e-mail; não é falha e não é tentada de novo. | — |
| `FAILED` | Esgotou as tentativas de envio. | — |

O diagrama completo dos estados está em [`docs/db/notificacao-mongodb.md`](../db/notificacao-mongodb.md#estados).

### 2.6 Mecanismos de falha

```text
fila principal (notification.appointments)
   │ falhou o processamento: 3 tentativas com espera crescente, no listener
   ▼
rejeição sem reenfileirar ──► hospital.appointments.dlx ──► notification.appointments.dlq
                                                          (fim: inspeção no painel)

envio de e-mail (independente da mensagem)
   │ SMTP fora: retry curto (Resilience4j); circuito abre depois de falhas seguidas
   ▼
notificação volta a PENDING com failureReason ──► a varredura do minuto tenta de novo
   │ tentativas esgotadas
   ▼
FAILED
```

| Mecanismo | O que resolve | Onde |
|---|---|---|
| Retry do listener | Falha passageira no processamento (MongoDB lento). | `RabbitConfig` |
| DLQ | Mensagem malformada ou que sempre falha não trava a fila ([F4 SC-004](../../specs/004-notificacao/spec.md)). | `hospital.appointments.dlx`, `notification.appointments.dlq` |
| Retry e circuit breaker no envio | SMTP fora não derruba o serviço nem martela o servidor. | `EmailSender` |
| Estado `PENDING` com motivo | O e-mail é reenviado depois, sem depender da mensagem. | `DispatchService` |
| Fila durável | Serviço parado não perde anúncio ([F4 SC-003](../../specs/004-notificacao/spec.md)). | RabbitMQ |

Uma notificação vai para `FAILED` depois de 3 tentativas de envio, como no
[modelo](../db/notificacao-mongodb.md#estados). Os parâmetros do Resilience4j e das tentativas estão
fixados na [seção 6.3](#63-parâmetros-fixados).

---

## 3. Mensageria e nomes

O serviço só **consome**. O lado de quem produz está no [DAS do agendamento](DAS-agendamento.md#3-mensageria-e-nomes).

| Item | Valor |
|---|---|
| Exchange | `hospital.appointments` (topic, durável) |
| Fila | `notification.appointments`, durável, binding `appointment.*` |
| Dead-letter | exchange `hospital.appointments.dlx` (direct) → fila `notification.appointments.dlq` |
| Confirmação | ack manual, depois de gravar no MongoDB |
| Tentativas | 3, com espera crescente; depois, rejeição sem reenfileirar |
| Desserialização | JSON para o `AppointmentAnnouncement` próprio do serviço (contrato duplicado) |
| Quem cria | O próprio serviço declara exchange, fila, bindings, DLX e DLQ como `@Bean` |
| Conexão | `rabbitmq:5672` no compose; painel em http://localhost:15672 |
| Situação | 🟢 existe: broker · 🔵 planejado: topologia e listener |

---

## 4. Atributos de qualidade

- **Confiabilidade**
  - O mesmo anúncio entregue duas vezes gera exatamente 1 e-mail e 1 lembrete ([F4 SC-002](../../specs/004-notificacao/spec.md)).
  - Nenhum lembrete é enviado mais de uma vez ([F4 SC-005](../../specs/004-notificacao/spec.md)).
  - Com o serviço parado, 100% dos agendamentos continuam aceitos e os avisos saem quando ele volta
    ([F4 SC-003](../../specs/004-notificacao/spec.md)).
  - 100% das mensagens malformadas vão para a DLQ, e a fila principal segue ([F4 SC-004](../../specs/004-notificacao/spec.md)).
- **Desempenho**
  - E-mail na caixa de entrada de teste em menos de 10 s depois de agendar ([F4 SC-001](../../specs/004-notificacao/spec.md)).
  - O lembrete sai com até 1 minuto de atraso (a varredura roda a cada minuto).
  - Volume de envios por hora e limite do servidor SMTP real: _A definir com stakeholders._
- **Escalabilidade**
  - A fila aceita consumidores concorrentes, e a reserva atômica permite mais de uma instância sem
    envio duplicado.
- **Segurança**
  - Sem API de negócio, sem superfície além do Actuator.
  - O e-mail do paciente está no banco e no anúncio; não deve ir para os logs.
- **Manutenibilidade**
  - ArchUnit: `messaging` e `scheduler` → `service` → `repository`; `messaging`, `scheduler` e `mail`
    não acessam `repository`; `document` não depende de outro pacote; sem `@Transactional`.
- **Observabilidade**
  - Actuator com a saúde do MongoDB e do RabbitMQ; métricas de notificações por estado, do circuito
    do SMTP e do consumo; logs com `appointmentId` e `eventId`.

---

## 5. Persistência

MongoDB 8, banco `notification`, porta 27017 em local; migrações com Mongock. Por que MongoDB e não
PostgreSQL: documentos sem junção, idempotência na própria chave, reserva atômica num documento e TTL
nativo ([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)). Modelo completo,
validadores e migrações em [`docs/db/notificacao-mongodb.md`](../db/notificacao-mongodb.md).

| Coleção | Um documento por | `_id` | Índices principais |
|---|---|---|---|
| `notification` | aviso (confirmação, alteração, cancelamento, lembrete) | `eventId:type` | `(status, sendAt)` para a varredura; único parcial `appointmentId` para o lembrete pendente; `(appointmentId, type)` |
| `processed_event` | anúncio já processado | `eventId` | TTL de 30 dias |

- **Cópias do anúncio.** `patientName`, `scheduledAt`, `doctorName` e `recipient` ficam no
  documento: 24 horas depois, na hora do lembrete, o serviço não pode perguntar ao agendamento.
- **TTL seguro.** Se um anúncio com mais de 30 dias for reentregue, o `_id` da notificação ainda
  impede a duplicidade.
- **Retenção das notificações enviadas** e backup: _A definir com stakeholders._

---

## 6. Situação da implementação

### 6.1 Existe

| Item | Onde | Situação |
|---|---|---|
| Spec F4 com critérios de aceite | `specs/004-notificacao` | 🟢 existe |
| Modelo das coleções, índices e validadores | `docs/db/notificacao-mongodb.md` | 🟢 existe |
| Módulo com as dependências (MongoDB, Mongock, RabbitMQ, Mail, Resilience4j, Actuator) | `notification-service/pom.xml` | 🟢 existe |
| Pacotes das camadas com `package-info` e classe de aplicação | `notification-service/src/main/java` | 🟢 existe · 🔵 planejado: classes de cada sprint |
| 12 regras ArchUnit | `ArchitectureTest` | 🟢 existe |
| Imagem do serviço e bloco no compose, sem chave do JWT; teste de contexto com Testcontainers MongoDB | `Dockerfile` (alvo `notification`), `docker-compose.yml`, `NotificationServiceApplicationIT` | 🟢 existe |
| MongoDB, RabbitMQ e Mailpit | `docker-compose.yml` | 🟢 existe · 🔵 planejado: coleções e topologia |

### 6.2 Planejado

1. **Sprint 3:** topologia como `@Bean`; listener com retry e rejeição sem reenfileirar;
   `NotificationService` e `DispatchService`; changelogs Mongock (validadores, índice único parcial do
   lembrete, TTL) e `@EnableMongock`; `ReminderScheduler`; `EmailSender` com Resilience4j; texto
   simples por tipo (data, hora, médico e especialidade); testes com Testcontainers RabbitMQ e
   MongoDB e Awaitility.
2. **Sprint 5:** métricas de notificações por estado e do circuito do SMTP; saúde do broker;
   procedimento de reprocessamento da DLQ.

### 6.3 Parâmetros fixados

| Parâmetro | Valor |
|---|---|
| Tentativas no listener | 3, com espera de 1 s, 2 s e 4 s; esgotadas, rejeição sem reenfileirar → `notification.appointments.dlq` |
| Envio de e-mail | timeout de 5 s; `Retry` do Resilience4j com até 2 repetições e espera de 2 s |
| Circuit breaker do SMTP | janela deslizante de 10 chamadas; abre com 50 % de falha; 30 s aberto; 3 chamadas de prova |
| Tentativas de envio por notificação | 3 ciclos do agendador (um por minuto); na terceira falha, `FAILED` com o motivo |
| Reprocessamento da DLQ | manual e documentado no README (Sprint 5): mover as mensagens no painel do RabbitMQ |

---

## 7. Riscos e pontos de atenção

- **Mongock e a geração 4 do Spring Boot.** O Mongock 5.5.1 declara suporte ao Spring Data
  MongoDB 4; o Boot 4.2 traz a geração seguinte. O módulo compila com ele, e a ativação
  (`@EnableMongock`) só acontece na Sprint 3, com o primeiro changelog e um teste com Testcontainers.
  Se não for compatível, a alternativa registrada é aplicar validadores e índices por
  `MongoTemplate` num `ApplicationRunner` idempotente, com um novo ADR.
- **E-mail enviado e estado não gravado.** Se o serviço cair entre o envio (passo 9) e a marcação
  `SENT` (passo 10), a notificação fica `SENDING`. Sem tratamento, ela nunca é reenviada; com um
  "devolver para `PENDING` o que está `SENDING` há muito tempo", ela é reenviada e o paciente pode
  receber duas vezes. A escolha (perder um aviso raro ou duplicar um aviso raro) fica para a Sprint 3.
- **Mailpit não é um servidor real.** Ele aceita tudo; rejeição de destinatário, limite de envio e
  atraso de entrega de um SMTP real não aparecem nos testes locais.
- **Dados pessoais.** Nome e e-mail do paciente ficam guardados nas notificações sem prazo definido.
- **Relógio.** O lembrete depende do horário do servidor e do fuso da consulta (`timestamptz` no
  anúncio). Servidores com relógio desajustado enviam fora de hora.

---

## 8. Governança e referências

- **ADRs que regem este serviço:**
  [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md) (camadas, sem API),
  [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (RabbitMQ só para as notificações),
  [ADR-010](../adr/ADR-010-consumidores-idempotentes.md) (idempotência),
  [ADR-014](../adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) (notificação tipada),
  [ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) (MongoDB).
- **C4:** [contêineres](../c4/containers.drawio) e [componentes](../c4/componentes-notificacoes.drawio).
- **Referências:**
  - [Notificações em camadas](../arquitetura/notificacao-camadas.md): pacotes, fluxos, padrões,
    desvios e regras do build;
  - [Modelo MongoDB](../db/notificacao-mongodb.md);
  - aulas: Fase 3, Mensageria, [Aulas 4](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-04-introducao-ao-rabbitmq.pdf) e
    [5](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf); Fase 3, Resiliência,
    [Aulas 2](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-02-padroes-de-resiliencia.pdf) e
    [3](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-03-implementacao-de-resiliencia-em-java.pdf); Fase 2,
    [Spring Data, Aula 4 — MongoDB](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf) — mapa
    completo em [`referencias/`](../referencias/README.md#aulas);
  - [DAS do sistema](DAS-sistema-distribuido.md).

---

## 9. Histórico

| Data | Versão | Alteração | Autor |
|---|---|---|---|
| 16/12/2026 | 0.1 | Criação do documento: camadas sem API, consumo pelo RabbitMQ com DLQ, gravar antes de enviar, reserva atômica, lembrete de 24 h e circuit breaker no SMTP. | Felipe Dias Mac Dowell |
| 16/12/2026 | 0.2 | Referências às aulas da Pós-Tech e aos projetos guardados em `docs/referencias`. | Felipe Dias Mac Dowell |
| 18/12/2026 | 1.0 | Versão final para a Sprint 1: resumo para o arquiteto, parâmetros fixados e situação com os esqueletos e as regras ArchUnit da Sprint 0. | Felipe Dias Mac Dowell |
| 19/12/2026 | 1.1 | Situação ao fim da Sprint 1: imagem, bloco no compose e teste de contexto com o MongoDB. | Felipe Dias Mac Dowell |
