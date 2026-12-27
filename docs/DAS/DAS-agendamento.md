# DAS — Serviço de agendamento

**DAS · Documento de Arquitetura de Software · `scheduling-service`**

Como o serviço que escreve as consultas é organizado por dentro, e como ele anuncia cada mudança para
o resto do sistema sem nunca perder um anúncio.

| Campo | Valor |
|---|---|
| **Autor** | Felipe Dias Mac Dowell |
| **Versão** | 1.1 — situação ao fim da Sprint 1, 19/12/2026 |
| **Sistema** | `scheduling-service`, um dos três serviços do [sistema hospitalar](DAS-sistema-distribuido.md) |
| **Escopo** | Autenticação e emissão do token, agendamento, remarcação, cancelamento, registro do atendimento, a API REST, o banco do serviço e a caixa de saída que alimenta o Kafka e o RabbitMQ. O que os consumidores fazem com o anúncio está nos DAS do [histórico](DAS-historico.md) e das [notificações](DAS-notificacoes.md). |
| **Situação** | Em construção — identidade, emissão do token e proteção da API existem (Sprint 1, F1); consultas e caixa de saída na Sprint 2. |

**Legenda da situação.** O documento usa só dois status, nas tabelas e nos diagramas:

- 🟢 **existe** — já está no repositório e funciona hoje.
- 🔵 **planejado** — ainda vai ser feito.

Quando algo já existe mas vai ganhar uma parte nova, a situação mostra os dois, cada um com a sua cor:
🟢 existe · 🔵 planejado: _a parte nova_.

## Resumo para o arquiteto

| Tema | Decisão |
|---|---|
| Papel | Único escritor de consultas e de identidade; emite o token ([ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md)). |
| Arquitetura | Arquitetura Limpa em quatro anéis; Spring só em `infrastructure`; composição em `CompositionConfig` ([ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md)). |
| API | REST `/api/v1`, edição com `ETag`/`If-Match` (412 e 428), erros em `ProblemDetail`, OpenAPI ([ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md)). |
| Garantia central | Fato e anúncio na mesma transação; publicação após o commit; uma entrega por canal com varredura a cada 5 s ([ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md)). |
| Prova em build | 30 regras ArchUnit: 15 de anéis e nomes (`ArchitectureTest`), 15 de módulos da infraestrutura (`InfrastructureModulesTest`); testes `F1_CA1` a `F1_CA14`. |
| Em aberto | Tempo de resposta e volume: a definir com stakeholders. |

## Sumário

- [Resumo para o arquiteto](#resumo-para-o-arquiteto)
- [1. Visão geral](#1-visão-geral)
- [2. Visão arquitetural](#2-visão-arquitetural)
  - [2.1 Lugar no sistema](#21-lugar-no-sistema)
  - [2.2 Componentes (C4 nível 3)](#22-componentes-c4-nível-3)
  - [2.3 API REST](#23-api-rest)
  - [2.4 Sequência: agendar](#24-sequência-agendar)
  - [2.5 Sequência: remarcar com controle de versão](#25-sequência-remarcar-com-controle-de-versão)
  - [2.6 Caixa de saída por canal](#26-caixa-de-saída-por-canal)
- [3. Mensageria e nomes](#3-mensageria-e-nomes)
- [4. Atributos de qualidade](#4-atributos-de-qualidade)
- [5. Persistência](#5-persistência)
- [6. Situação da implementação](#6-situação-da-implementação)
- [7. Riscos e pontos de atenção](#7-riscos-e-pontos-de-atenção)
- [8. Governança e referências](#8-governança-e-referências)
- [9. Histórico](#9-histórico)

---

## 1. Visão geral

O agendamento é a **fonte da verdade** das consultas: é o único serviço que as cria e altera. Ele
também é o emissor do token que o histórico confia. Como é o serviço com mais regras de negócio
(agenda livre, transições de status, controle de concorrência, autoria), ele é construído em
**Arquitetura Limpa**: as regras ficam em Java puro, testáveis sem Spring, e o framework fica preso à
camada de fora ([ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md)).

Especificações que ele cumpre: [F1 — autenticação](../../specs/001-autenticacao/spec.md),
[F2 — agendar](../../specs/002-agendar-consulta/spec.md) e
[F3 — modificar](../../specs/003-modificar-consulta/spec.md).

### Escopo

**Dentro do escopo**

- Troca de usuário e senha (HTTP Basic) por um JWT RS256.
- Agendar, ler, remarcar (data e/ou médico), cancelar e registrar o atendimento.
- Regras: data futura, motivo até 500 caracteres, médico sem outra consulta no horário (RN2),
  transições de status, observação obrigatória no atendimento, versão obrigatória nas alterações.
- Autoria por referência: quem criou, cancelou e atendeu fica gravado pelo `uid` do token.
- Anúncio de cada mudança, gravado na mesma transação e entregue ao Kafka e ao RabbitMQ.

**Fora do escopo**

- Listagens e filtros de consultas: é o papel do histórico ([F2 FR-011](../../specs/002-agendar-consulta/spec.md)).
- Envio de e-mail: é o papel das notificações.
- Cadastro de pessoas por API: os usuários de demonstração (`dr.house`, `enf.ana` e `paciente.maria`)
  entram por migração.

### Regras e onde moram

| Regra | Camada | Classe |
|---|---|---|
| Data futura (F2 RN1), motivo ≤ 500, transições (F3 FR-013), observação obrigatória (F3 FR-007) | domain | `Appointment`, `Encounter` |
| Agenda livre (F2 RN2) | application | `ScheduleAvailabilityPolicy` + índice único parcial no banco |
| Anúncio na mesma transação, uma entrega por canal (F2 FR-010) | application + infrastructure | `IAnnouncementGateway`, `IUnitOfWork`, publicadores |
| Versão divergente (F3 FR-009) e ausente (F3 FR-015) | infrastructure + domain | `If-Match` → `VersionConflictException` |
| Perfil por operação (F1 FR-008) | infrastructure | `@PreAuthorize` nos `*RestController` |
| Autoria por referência (F2 FR-012, F3 FR-014) | application | o caso de uso recebe o `uid` do token como dado |

Transições permitidas, e nenhuma outra: SCHEDULED → SCHEDULED (remarcação), SCHEDULED → CANCELLED,
SCHEDULED → COMPLETED. Alterar uma consulta CANCELLED ou COMPLETED devolve 422.

---

## 2. Visão arquitetural

### 2.1 Lugar no sistema

```mermaid
flowchart LR
  equipe([Médico e Enfermeiro])
  ag["scheduling-service :8081"]
  db[("db-scheduling · PostgreSQL :5433")]
  kf{{"Kafka · hospital.appointments.events"}}
  mq{{"RabbitMQ · hospital.appointments"}}
  hi["history-service"]
  no["notification-service"]
  equipe -- "REST/JSON · Basic → JWT" --> ag
  ag -- "JDBC · uma transação" --> db
  ag -- "canal KAFKA · chave appointmentId" --> kf
  ag -- "canal RABBITMQ · appointment.type" --> mq
  kf --> hi
  mq --> no
  ag -. "chave pública (configuração, não chamada)" .-> hi
```

_Figura 1 — O agendamento só recebe chamadas dos usuários e só fala com o seu banco e com os brokers.
O histórico recebe a chave pública por configuração para verificar o token._

### 2.2 Componentes (C4 nível 3)

Fonte editável: [`docs/c4/componentes-agendamento.drawio`](../c4/componentes-agendamento.drawio).
Detalhe dos pacotes, fluxos e regras ArchUnit: [`docs/arquitetura/agendamento-arquitetura-limpa.md`](../arquitetura/agendamento-arquitetura-limpa.md).

```mermaid
flowchart TB
  subgraph INFRA["infrastructure — o único pacote com Spring"]
    rest["AppointmentRestController<br/>AuthRestController"]
    seg["Security + JwtTokenEncoder"]
    jpa["persistence/jpa<br/>TransactionalUnitOfWork"]
    pk["messaging/kafka<br/>AnnouncementPublisherKafka"]
    pr["messaging/rabbitmq<br/>AnnouncementPublisherRabbit"]
    comp["CompositionConfig"]
  end
  subgraph ADAPTER["adapter"]
    ctl["AppointmentController<br/>AuthController"]
    gw["Gateways e data sources"]
    pre["AppointmentPresenter"]
  end
  subgraph APP["application"]
    uc["Casos de uso"]
    pol["ScheduleAvailabilityPolicy"]
    port["Portas: I*Gateway,<br/>IAnnouncementGateway, IUnitOfWork"]
  end
  subgraph DOM["domain — só JDK"]
    ent["Appointment, Encounter,<br/>pessoas, value objects"]
  end
  rest --> ctl --> uc --> ent
  uc --> pol
  uc --> port
  gw -. implementa .-> port
  jpa -. implementa .-> gw
  pk -. implementa IAnnouncementPublisher .-> gw
  pr -. implementa IAnnouncementPublisher .-> gw
  ctl --> pre
```

_Figura 2 — As quatro camadas. As setas cheias são chamadas; as tracejadas, implementação de uma
interface declarada numa camada mais interna. Toda dependência de código aponta para dentro._

| Componente | Camada | Papel | Situação |
|---|---|---|---|
| `User`, `Role`, `Guard`, `DomainException`, `InvariantViolationException`, `InconsistentDataException` | domain | Invariantes do usuário e a identificação de paciente do token, sem framework; entidade com fábricas `create`/`restore` e setters que revalidam, no padrão da referência da Fase 2. | 🟢 existe |
| `Appointment`, `Encounter`, pessoas, value objects, demais exceções | domain | Invariantes e transições, sem framework. | 🔵 planejado |
| Casos de uso (`LoadCredential`, `IssueToken`; `Schedule`, `Find`, `Reschedule`, `Cancel`, `RecordEncounter`) | application | Um por intenção do usuário; fábrica `create(...)` e método `run(dto)`. | 🟢 existe: os dois de autenticação · 🔵 planejado: os de consulta |
| `ScheduleAvailabilityPolicy` | application | RN2 pela porta, antes de gravar. | 🔵 planejado |
| Portas (`IUserGateway`, `ITokenGateway`; `IAppointmentGateway`, `IAnnouncementGateway`, `IUnitOfWork`…) | application | O que o núcleo precisa do mundo de fora. Sem `IPasswordEncoder`: nenhum caso de uso cifra senha na F1 ([research R2](../../specs/001-autenticacao/research.md#r2--quem-confere-a-senha)). | 🟢 existe: as de identidade e token · 🔵 planejado: as de consulta e anúncio |
| `AuthController`, `AppointmentController` | adapter | Montam gateways e casos de uso; pedem a publicação depois do commit. | 🟢 existe: `AuthController` · 🔵 planejado: `AppointmentController` |
| Gateways e data sources | adapter | Entidade ↔ registro `*Data`; `UserGateway` e `TokenGateway` traduzem o prefixo `ROLE_`. | 🟢 existe: usuário e token · 🔵 planejado: consulta e anúncio |
| `AuthPresenter`, `AppointmentPresenter` | adapter | Saída do caso de uso → `*View`. | 🟢 existe: `AuthPresenter` · 🔵 planejado: `AppointmentPresenter` |
| `*RestController`, `ProblemDetail`, springdoc | infrastructure | HTTP, `@PreAuthorize` com as constantes de `Permissions`, `ETag`/`If-Match`, erros RFC 9457. | 🟢 existe: `AuthRestController`, `ProblemDetailAdvice`, `OpenApiConfig` · 🔵 planejado: `AppointmentRestController` |
| Segurança e token | infrastructure | Basic só em `/auth/token`, Resource Server no resto, `JwtTokenEncoder` (Nimbus, RS256), BCrypt. | 🟢 existe |
| `persistence/jpa` | infrastructure | `*JpaEntity`, `*DataSourceJpa`, `TransactionalUnitOfWork`. | 🟢 existe: usuário e perfil · 🔵 planejado: consulta, anúncio e unidade de trabalho |
| `messaging/kafka` | infrastructure | `AnnouncementPublisherKafka` e varredura do canal KAFKA. | 🔵 planejado |
| `messaging/rabbitmq` | infrastructure | `AnnouncementPublisherRabbit` e varredura do canal RABBITMQ. | 🔵 planejado |
| `CompositionConfig` | infrastructure | Raiz de composição: o único ponto que conhece todas as implementações. | 🟢 existe · 🔵 planejado: os beans de consulta |

A troca de RabbitMQ por dois canais só mexeu na camada de fora: o caso de uso continua chamando
`IAnnouncementGateway.register(...)` e não sabe que existem brokers
([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)).

### 2.3 API REST

Contrato completo, com exemplos de corpo e de erro, no [roadmap](../roadmap.md#rest-do-agendamento).
Documentação interativa pelo springdoc (Swagger UI) só no perfil `local`, com os esquemas `basic` e `bearer` desde a Sprint 1; as rotas de consulta entram na Sprint 2.

| Método e rota | Operação | Perfis | Sucesso |
|---|---|---|---|
| `POST /api/v1/auth/token` (Basic) | obter token | todos | 200 |
| `POST /api/v1/appointments` | agendar | DOCTOR, NURSE | 201 + `Location` + `ETag` |
| `GET /api/v1/appointments/{id}` | ler uma consulta | DOCTOR, NURSE | 200 + `ETag` |
| `PATCH /api/v1/appointments/{id}` | remarcar e/ou trocar o médico | DOCTOR, NURSE | 200 + `ETag` |
| `POST /api/v1/appointments/{id}/cancelamento` | cancelar | DOCTOR, NURSE | 200 + `ETag` |
| `POST /api/v1/appointments/{id}/atendimento` | registrar atendimento | DOCTOR | 200 + `ETag` |

| Situação | Status |
|---|---|
| Validação (data não futura, motivo longo, corpo vazio) | 400 |
| Sem token, token inválido ou expirado | 401 |
| Perfil sem permissão | 403 |
| Paciente, médico ou consulta inexistente | 404 |
| Conflito de agenda | 409 |
| `If-Match` com versão desatualizada | 412 |
| Transição de status proibida | 422 |
| `If-Match` ausente | 428 |

O PATIENT não tem nenhuma operação aqui: lê o próprio histórico pelo GraphQL do histórico
([ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md)).

### 2.4 Sequência: agendar

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant C as Cliente
    participant R as AppointmentRestController
    participant CT as AppointmentController
    participant UC as ScheduleAppointmentUseCase
    participant DB as db-scheduling
    participant P as Publicadores
    participant B as Kafka e RabbitMQ

    rect rgba(43, 108, 176, 0.12)
        Note over C,B: PLANEJADO
        C->>R: 1. POST /api/v1/appointments (Bearer)
        R->>R: 2. @PreAuthorize, validação sintática
        R->>CT: 3. agendar(request, uid)
        CT->>UC: 4. run(dto) dentro do IUnitOfWork
        UC->>UC: 5. Appointment.schedule — data futura, motivo
        UC->>DB: 6. ScheduleAvailabilityPolicy — médico livre?
        alt horário ocupado
            UC-->>R: ScheduleConflict → 409, nada é gravado
        end
        UC->>DB: 7. grava consulta (versão 1)
        UC->>DB: 8. published_event + entrega KAFKA + entrega RABBITMQ
        DB-->>CT: 9. commit
        CT-->>C: 10. 201, Location, ETag "1"
        CT->>P: 11. publishPending() — depois do commit
        P->>B: 12. uma publicação por canal
        alt broker fora do ar
            P->>DB: entrega fica PENDING; a varredura do canal tenta de novo
        else confirmado pelo broker
            P->>DB: 13. entrega = PUBLISHED, delivered_at
        end
    end
```

_Figura 3 — Agendar. A transação termina no passo 9; nada depois dele pode desfazer a appointment._

- **Passos 7 e 8 numa transação só**: não existe consulta sem anúncio, nem anúncio de consulta que
  não foi gravada ([F2 SC-004](../../specs/002-agendar-consulta/spec.md)).
- **O índice único parcial** `uk_appointment_schedule_doctor` (`doctor_id`, `scheduled_at`, onde o status não
  é CANCELLED) também garante a RN2: duas requisições simultâneas para o
  mesmo médico e horário não passam as duas, mesmo que ambas vejam o horário livre no passo 6.
- **O passo 11 é pedido pelo adapter**, não pelo caso de uso: "depois do commit" é detalhe de
  infraestrutura, e o núcleo não depende dele.

### 2.5 Sequência: remarcar com controle de versão

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant A as Enfermeiro A
    participant B as Médico B
    participant AG as agendamento

    rect rgba(43, 108, 176, 0.12)
        Note over A,AG: PLANEJADO
        A->>AG: GET /consultas/9f1c
        AG-->>A: 200, ETag "3"
        B->>AG: GET /consultas/9f1c
        AG-->>B: 200, ETag "3"
        A->>AG: PATCH /consultas/9f1c, If-Match "3"
        AG-->>A: 200, ETag "4" — anúncio APPOINTMENT_RESCHEDULED, versão 4
        B->>AG: POST /consultas/9f1c/cancelamento, If-Match "3"
        AG-->>B: 412 — a versão mudou; nada é gravado
    end
```

_Figura 4 — A segunda alteração concorrente sempre perde, e perde de forma explícita
([F3 SC-003](../../specs/003-modificar-consulta/spec.md)). Sem `If-Match`, a resposta é 428._

### 2.6 Caixa de saída por canal

| Tabela | Uma linha por | Colunas principais |
|---|---|---|
| `published_event` | anúncio | `id` (= `eventId`), `type`, `appointment_id`, `version`, `payload`, `occurred_at` |
| `event_delivery` | anúncio × canal | `event_id`, `channel` (KAFKA, RABBITMQ), `status` (PENDING, PUBLISHED), `attempts`, `last_error`, `delivered_at` |

| Mecanismo | Como funciona |
|---|---|
| Caminho rápido | Depois do commit, o controller pede a publicação das entregas pendentes daquela consulta. |
| Varredura | Uma por canal (`@Scheduled`), lê `(channel, status = PENDING)` pelo índice `ix_event_delivery_sweep` e reenvia. No canal KAFKA, em ordem de `occurred_at`, para não inverter a ordem de uma consulta. |
| Duplicidade | Caminho rápido e varredura podem publicar a mesma entrega duas vezes: a entrega é "pelo menos uma vez" e os consumidores são idempotentes ([ADR-010](../adr/ADR-010-consumidores-idempotentes.md)). |
| Falha de um broker | Só as entregas daquele canal ficam pendentes; o outro canal segue. |
| Intervalo da varredura e limite de tentativas | A cada 5 s, sem limite de tentativas ([parâmetros](#63-parâmetros-fixados)). |

Decisões: [ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) e
[ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md). Modelo:
[`docs/db/README.md`](../db/README.md#a-caixa-de-saída).

---

## 3. Mensageria e nomes

O agendamento só **produz**. Nomes de tópico, fila e DLQ, e o lado de quem consome, estão no
[DAS do sistema](DAS-sistema-distribuido.md#3-mensageria-e-nomes).

| Item | Kafka | RabbitMQ |
|---|---|---|
| Destino | tópico `hospital.appointments.events` | exchange `hospital.appointments` (topic) |
| Chave / roteamento | `appointmentId` | `appointment.scheduled`, `appointment.rescheduled`, `appointment.cancelled`, `appointment.completed` |
| Garantia do produtor | `acks=all`, `enable.idempotence=true` | *publisher confirms*, mensagem persistente |
| Cabeçalhos | `eventId`, `type` | `eventId`, `type`, `contentType=application/json` |
| Corpo | o `payload` de `published_event`, igual nos dois canais | idem |
| Conexão | `kafka:29092` no compose, `localhost:9092` fora dele | `rabbitmq:5672` |
| Situação | 🔵 planejado | 🔵 planejado |

---

## 4. Atributos de qualidade

- **Segurança**
  - Senhas em BCrypt; nenhum hash fora do formato `$2a$` ([F1 SC-003](../../specs/001-autenticacao/spec.md)).
  - A chave privada RSA entra por arquivo montado ou variável de ambiente, nunca pelo repositório
    ([F1 SC-004](../../specs/001-autenticacao/spec.md)).
  - Token de 1 hora; expirado, adulterado ou de outra chave é recusado
    ([F1 SC-005](../../specs/001-autenticacao/spec.md)).
  - 100% das linhas da matriz de permissões cobertas por teste ([F1 SC-002](../../specs/001-autenticacao/spec.md)).
- **Confiabilidade**
  - Tentativa inválida não muda a contagem de consultas nem de anúncios ([F2 SC-003](../../specs/002-agendar-consulta/spec.md)).
  - Toda alteração aceita tem exatamente um anúncio do tipo certo ([F3 SC-004](../../specs/003-modificar-consulta/spec.md)).
  - Broker fora do ar não impede agendar.
- **Desempenho**
  - Tempo de resposta e volume esperado: _A definir com stakeholders._ Nenhuma operação espera um
    broker para responder.
- **Manutenibilidade**
  - Regra de dependência verificada pelo ArchUnit: `domain` sem dependência do projeto, `application`
    só de `domain`, `adapter` nunca de `infrastructure`, Spring, JPA, AMQP, Kafka e Nimbus só em
    `infrastructure`.
  - Casos de uso testados com gateways simulados, sem contexto Spring.
- **Observabilidade**
  - Actuator (`health` com banco, Kafka e RabbitMQ; `info`; `prometheus`); logs com `appointmentId` e
    `eventId`. Métricas sugeridas: entregas pendentes por canal e idade da mais antiga.

---

## 5. Persistência

PostgreSQL 16, banco `scheduling`, porta 5433 em local. Modelo e imagens em
[`docs/db/`](../db/README.md) (versões v1 e v2).

| Migração | Tabelas |
|---|---|
| `V1__identity_and_people.sql` | `role`, `user_account`, `user_role`, `patient`, `doctor`, `nurse` e os usuários de demonstração |
| `V2__appointment_and_encounter.sql` | `appointment` (com o índice único parcial da RN2) e `encounter` |
| `V3__published_event.sql` | `published_event` e `event_delivery` |

![Modelo do agendamento](../db/images/v2-agendamento.svg)

_Figura 5 — Tabelas do agendamento, com a caixa de saída à direita. Fonte: [`v2-agendamento.dbml`](../db/v2-agendamento.dbml)._

- **Versão** em `appointment`, incrementada a cada alteração aceita; é o `ETag` e a `version` do anúncio.
- **Autoria por referência**: `registered_by_user_id`, `cancelled_by_user_id` e o médico do
  atendimento são chaves para `user_account` e `doctor`, não textos ([ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md)).
- **Limpeza da caixa de saída**: entregas publicadas há mais de 7 dias são expurgadas por uma
  tarefa diária (Sprint 5); o estado continua no tópico compactado e no histórico.

---

## 6. Situação da implementação

### 6.1 Existe

| Item | Onde | Situação |
|---|---|---|
| Specs F1, F2 e F3 com critérios de aceite | `specs/001` a `specs/003` | 🟢 existe |
| Modelo de dados com a caixa de saída por canal | `docs/db/v1`, `v2` | 🟢 existe |
| Módulo com as dependências (web, JPA, Flyway, Security, Kafka, RabbitMQ, springdoc, Actuator) | `scheduling-service/pom.xml` | 🟢 existe |
| Pacotes dos quatro anéis com `package-info`, classe de aplicação e `CompositionConfig` em `infrastructure.main` | `scheduling-service/src/main/java` | 🟢 existe · 🔵 planejado: classes de cada sprint |
| Identidade e token (F1): `V1__identity_and_people.sql` com a carga de demonstração, `POST /api/v1/auth/token`, cadeias Basic e JWT, respostas 401 e 403 em `ProblemDetail`, `Permissions` | `scheduling-service` | 🟢 existe |
| Testes `F1_CA1` a `F1_CA14` e testes de contexto com Testcontainers | `scheduling-service/src/test/java` | 🟢 existe |
| 30 regras ArchUnit | `ArchitectureTest`, `InfrastructureModulesTest` | 🟢 existe |
| Imagem do serviço e bloco no compose, com a chave privada montada só aqui | `Dockerfile` (alvo `scheduling`), `docker-compose.yml` | 🟢 existe |
| Banco `db-scheduling`, Kafka e RabbitMQ | `docker-compose.yml` | 🟢 existe · 🔵 planejado: tabelas de consulta, tópico e exchange |

### 6.2 Planejado

1. **Sprint 2 (F2, F3):** domínio com transições, casos de uso, `V2` e `V3`, `AppointmentRestController`
   com `ETag`/`If-Match`, `@PreAuthorize` com as constantes de `Permissions` e os testes de ponta a
   ponta de cada linha da matriz.
2. **Sprint 2 (caixa de saída):** `IAnnouncementGateway`, `AnnouncementPublisherKafka`, `AnnouncementPublisherRabbit`,
   uma varredura por canal, testes com Testcontainers PostgreSQL, Kafka e RabbitMQ.
3. **Sprint 5:** métricas de entregas pendentes e atrasadas, saúde dos dois brokers, expurgo.

### 6.3 Parâmetros fixados

| Parâmetro | Valor |
|---|---|
| Varredura de cada canal | a cada 5 s, lote de até 100 entregas `PENDING`, em ordem de `occurred_at` |
| Limite de tentativas por entrega | nenhum: uma entrega nunca é abandonada; da 10.ª tentativa em diante, log `WARN` e métrica de entregas atrasadas (Sprint 5) |
| Retenção | entregas `PUBLISHED` há mais de 7 dias são expurgadas por uma tarefa diária (Sprint 5); o estado continua no tópico compactado e no histórico |

O par RSA é gerado com OpenSSL em `certs/` (fora do Git): a chave privada é montada só no
agendamento, a pública só no histórico; o passo a passo está no README.

---

## 7. Riscos e pontos de atenção

- **Publicar sem a chave.** Um produtor Kafka sem `appointmentId` como chave espalha a consulta por
  partições e perde a ordem. Teste de integração do `AnnouncementPublisherKafka` confere a chave.
- **Varredura concorrente.** Com mais de uma instância do agendamento, duas varreduras podem pegar a
  mesma entrega. O efeito é duplicidade, que os consumidores toleram; reservar as linhas
  (`FOR UPDATE SKIP LOCKED`) evita o retrabalho. A decidir na Sprint 2.
- **Anúncio grande demais.** O anúncio carrega observações clínicas (texto livre). Limitar o tamanho
  na validação evita mensagens acima do limite do broker.
- **Dados pessoais no anúncio.** Nome e e-mail do paciente saem do serviço; ver o risco de retenção no
  tópico no [DAS do sistema](DAS-sistema-distribuido.md#8-riscos-e-pontos-de-atenção).

---

## 8. Governança e referências

- **ADRs que regem este serviço:**
  [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) (Arquitetura Limpa),
  [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) (REST),
  [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) (JWT RS256),
  [ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) (caixa de saída),
  [ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md) (permissões),
  [ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) (identidade),
  [ADR-014](../adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) (atendimento em tabela própria),
  [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (dois canais).
- **C4:** [contêineres](../c4/containers.drawio) e [componentes](../c4/componentes-agendamento.drawio).
- **Referências:**
  - [Arquitetura Limpa no agendamento](../arquitetura/agendamento-arquitetura-limpa.md): pacotes,
    fluxos, padrões, desvios e regras do build;
  - projeto de referência da Fase 2: [`postech-fase2-restaurantes-app`](../referencias/projetos/postech-fase2-restaurantes-app/docs/arquitetura/README.md)
    ([GitHub](https://github.com/felipe11dias/postech-fase2-restaurantes-app));
  - aulas: Fase 2, [Clean Architecture, Aulas 1 a 7](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-02-entendendo-a-arquitetura.pdf);
    Fase 3, [Segurança, Aulas 1](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) a
    [3](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-03-introducao-a-criptografia.pdf); Fase 3, Mensageria,
    [Aula 3](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) e
    [Aula 5](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) — mapa completo em
    [`referencias/`](../referencias/README.md#aulas);
  - [Roadmap](../roadmap.md): contrato REST e de eventos;
  - [DAS do sistema](DAS-sistema-distribuido.md).

---

## 9. Histórico

| Data | Versão | Alteração | Autor |
|---|---|---|---|
| 16/12/2026 | 0.1 | Criação do documento: Arquitetura Limpa, API REST, controle de versão por `ETag`, caixa de saída com entrega por canal (Kafka e RabbitMQ). | Felipe Dias Mac Dowell |
| 16/12/2026 | 0.2 | Referências às aulas da Pós-Tech e aos projetos guardados em `docs/referencias`. | Felipe Dias Mac Dowell |
| 18/12/2026 | 1.0 | Versão final para a Sprint 1: resumo para o arquiteto, parâmetros fixados e situação com os esqueletos e as regras ArchUnit da Sprint 0. | Felipe Dias Mac Dowell |
| 19/12/2026 | 1.1 | Situação ao fim da Sprint 1: identidade, emissão do token, cadeias de segurança e `Permissions` existem; 30 regras ArchUnit; sem a porta `IPasswordEncoder` na F1. | Felipe Dias Mac Dowell |
