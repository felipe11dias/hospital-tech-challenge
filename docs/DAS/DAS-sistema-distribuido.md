# DAS — Sistema Hospitalar distribuído

**DAS · Documento de Arquitetura de Software · `hospital-tech-challenge`**

Como os três serviços do sistema hospitalar dividem o trabalho, conversam e guardam os dados, vistos
como um sistema só.

| Campo | Valor |
|---|---|
| **Autor** | Felipe Dias Mac Dowell |
| **Versão** | 1.1 — situação ao fim da Sprint 1, 19/12/2026 |
| **Sistema** | `hospital-tech-challenge`: backend hospitalar do Tech Challenge da Fase 3 da Pós-Tech FIAP |
| **Escopo** | O sistema inteiro: os três serviços, os dois canais de mensagens, os três bancos, a autenticação entre eles e o ambiente local. A arquitetura interna de cada serviço tem DAS próprio: [agendamento](DAS-agendamento.md), [histórico](DAS-historico.md) e [notificações](DAS-notificacoes.md). |
| **Situação** | Em construção — a Sprint 0 entregou documentação, modelo de dados, infraestrutura local e os esqueletos dos três serviços; a Sprint 1 entregou a autenticação (F1) e os três serviços no compose. |

**Legenda da situação.** O documento usa só dois status, nas tabelas e nos diagramas:

- 🟢 **existe** — já está no repositório e funciona hoje.
- 🔵 **planejado** — ainda vai ser feito.

Quando algo já existe mas vai ganhar uma parte nova, a situação mostra os dois, cada um com a sua cor:
🟢 existe · 🔵 planejado: _a parte nova_. Exemplo: o contêiner do Kafka já sobe no compose, mas o tópico
ainda não foi criado → 🟢 existe · 🔵 planejado: tópico.

## Resumo para o arquiteto

| Tema | Decisão |
|---|---|
| Forma | Três serviços Spring Boot 4.2 / Java 21, um por responsabilidade do enunciado, cada um com o seu banco; nenhuma chamada síncrona entre eles ([ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md)). |
| Estilos | Agendamento: Arquitetura Limpa + REST (escrita). Histórico: camadas + GraphQL (leitura). Notificações: camadas, sem API ([ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) a [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md)). |
| Integração | Fato e anúncio na mesma transação (caixa de saída), uma entrega por canal: Kafka para o histórico (ordem por consulta, tópico compactado), RabbitMQ para as notificações (ack, retry, DLQ) ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md), [ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md)). |
| Consistência | Eventual entre serviços; consumidores idempotentes por `eventId` e `version`; o histórico se reconstrói relendo o tópico. |
| Segurança | JWT RS256 emitido pelo agendamento e verificado com a chave pública pelo histórico; perfil autorizado na borda ([ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)). |
| Prova em build | 57 regras ArchUnit (agendamento 30, histórico 15, notificações 12) e um teste `F<n>_CA<m>` por critério de aceite. |
| Em aberto | SLA, RTO, RPO e volume: a definir com stakeholders. Riscos na [seção 8](#8-riscos-e-pontos-de-atenção). |

## Sumário

- [Resumo para o arquiteto](#resumo-para-o-arquiteto)
- [1. Visão geral](#1-visão-geral)
- [2. Visão arquitetural](#2-visão-arquitetural)
  - [2.1 Contexto (C4 nível 1)](#21-contexto-c4-nível-1)
  - [2.2 Contêineres (C4 nível 2)](#22-contêineres-c4-nível-2)
  - [2.3 Componentes do sistema](#23-componentes-do-sistema)
  - [2.4 Sequência: agendar uma consulta](#24-sequência-agendar-uma-consulta)
  - [2.5 Autenticação entre os serviços](#25-autenticação-entre-os-serviços)
  - [2.6 Falhas e consistência](#26-falhas-e-consistência)
- [3. Mensageria e nomes](#3-mensageria-e-nomes)
  - [3.1 Kafka — histórico](#31-kafka--histórico)
  - [3.2 RabbitMQ — notificações](#32-rabbitmq--notificações)
  - [3.3 O anúncio](#33-o-anúncio)
  - [3.4 Caixa de saída por canal](#34-caixa-de-saída-por-canal)
- [4. Atributos de qualidade](#4-atributos-de-qualidade)
- [5. Persistência](#5-persistência)
- [6. Infraestrutura, entrega e observabilidade](#6-infraestrutura-entrega-e-observabilidade)
- [7. Situação da implementação](#7-situação-da-implementação)
- [8. Riscos e pontos de atenção](#8-riscos-e-pontos-de-atenção)
- [9. Governança e referências](#9-governança-e-referências)
- [10. Histórico](#10-histórico)

---

## 1. Visão geral

O enunciado do Tech Challenge pede um backend hospitalar com três responsabilidades separadas:
**agendar** consultas, **avisar** o paciente e **guardar o histórico** de consultas, com autenticação
por perfil (médico, enfermeiro, paciente), comunicação assíncrona por RabbitMQ ou Kafka e GraphQL na
consulta ao histórico. O projeto leva essa separação ao pé da letra: cada responsabilidade é um
serviço, com a arquitetura que o seu problema pede, a sua API (ou nenhuma) e o seu banco. Os serviços
só se falam por eventos ([ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md)).

| Serviço | Responsabilidade | Arquitetura | API | Banco | Recebe eventos por | DAS |
|---|---|---|---|---|---|---|
| `scheduling-service` | Autentica, emite o token, agenda, altera, cancela e registra o atendimento. É o único que escreve consultas. | Arquitetura Limpa | REST | PostgreSQL | — (só publica) | [DAS-agendamento](DAS-agendamento.md) |
| `history-service` | Guarda a cópia de leitura do histórico e a expõe. | Camadas | GraphQL (só leitura) | PostgreSQL | Kafka | [DAS-historico](DAS-historico.md) |
| `notification-service` | Grava e envia confirmações, alterações, cancelamentos e lembretes por e-mail. | Camadas | nenhuma de negócio | MongoDB | RabbitMQ | [DAS-notificacoes](DAS-notificacoes.md) |

### Usuários e partes interessadas

| Quem | O que espera do sistema |
|---|---|
| Enfermeiro | Agendar, remarcar e cancelar consultas; consultar o histórico de qualquer paciente. |
| Médico | O mesmo do enfermeiro e, só ele, registrar o atendimento com as observações clínicas. |
| Paciente | Ler o próprio histórico, e só o próprio; receber os avisos por e-mail. |
| Avaliador da FIAP | Subir o ambiente com um comando e validar cada requisito em menos de 15 minutos ([F6 SC-001](../../specs/006-operabilidade/spec.md)). |
| Equipe de desenvolvimento | Uma arquitetura por serviço, verificada no build, e decisões registradas. |

A interpretação das permissões do enunciado está no
[ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md) e na matriz da
[F1](../../specs/001-autenticacao/spec.md#matriz-de-permissões).

### Escopo

**Dentro do escopo**

- Os três serviços e a divisão de responsabilidades entre eles.
- Os dois canais de mensagens: Kafka para o histórico e RabbitMQ para as notificações
  ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)).
- A caixa de saída que garante que todo fato gravado seja anunciado, uma vez por canal.
- A autenticação por JWT emitido por um serviço e verificado por outro.
- Os três bancos, independentes, e o ciclo de vida dos dados entre eles.
- O ambiente local com Docker Compose, a esteira de CI, a saúde e as métricas.

**Fora do escopo**

- Frontend: o cliente é o Postman (collection em [`postman/`](../../postman/README.md), mantida a cada sprint, [F6](../../specs/006-operabilidade/spec.md)).
- Cadastro de pessoas por API: os usuários de demonstração entram por migração ([F1 FR-010](../../specs/001-autenticacao/spec.md)).
- Recuperação de senha, SMS e notificação push.
- Implantação em nuvem ou Kubernetes, alta disponibilidade e brokers com mais de um nó: o alvo é a
  máquina do avaliador.

---

## 2. Visão arquitetural

### 2.1 Contexto (C4 nível 1)

Fonte editável: [`docs/c4/contexto.drawio`](../c4/contexto.drawio).

```mermaid
flowchart TB
  enf([Enfermeiro])
  med([Médico])
  pac([Paciente])
  sis["Sistema Hospitalar<br/>agendamento · histórico · notificações"]
  smtp["Servidor de e-mail (SMTP)<br/>Mailpit em ambiente local"]
  enf -- "comandos e consultas · REST e GraphQL, JWT" --> sis
  med -- "comandos e consultas · REST e GraphQL, JWT" --> sis
  pac -- "lê o próprio histórico · GraphQL, JWT" --> sis
  sis -- "confirmações, alterações, cancelamentos, lembretes" --> smtp
  smtp -. "entrega o e-mail" .-> pac
```

_Figura 1 — O sistema, quem o usa e a única dependência externa._

### 2.2 Contêineres (C4 nível 2)

Fonte editável: [`docs/c4/containers.drawio`](../c4/containers.drawio).

```mermaid
flowchart LR
  equipe([Médico e Enfermeiro])
  pac([Paciente])
  subgraph SH[Sistema Hospitalar]
    ag["scheduling-service :8081<br/>Arquitetura Limpa · REST"]
    dbA[("db-scheduling<br/>PostgreSQL :5433")]
    kf{{"Kafka · hospital.appointments.events<br/>compactado, chave appointmentId"}}
    mq{{"RabbitMQ · hospital.appointments<br/>topic → notification.appointments"}}
    hi["history-service :8083<br/>camadas · GraphQL"]
    dbH[("db-history<br/>PostgreSQL :5435")]
    no["notification-service :8082<br/>camadas · sem API"]
    dbN[("db-notification<br/>MongoDB :27017")]
  end
  smtp["SMTP · Mailpit :8025"]
  equipe -- "1 · token e comandos (REST)" --> ag
  equipe -- "consulta históricos (GraphQL)" --> hi
  pac -- "lê o próprio histórico (GraphQL)" --> hi
  ag -- "2 · consulta + anúncio, uma transação" --> dbA
  ag -- "3a · canal KAFKA" --> kf
  ag -- "3b · canal RABBITMQ" --> mq
  kf -- "4a · grupo history-service" --> hi
  hi -- "5a · upsert por consulta" --> dbH
  mq -- "4b · ack manual" --> no
  no -- "5b · notificações" --> dbN
  no -- "6b · e-mail" --> smtp
```

_Figura 2 — Contêineres e o caminho de um anúncio. Os números dão a ordem do fluxo de agendar; o ramo
"a" é o do histórico e o "b" é o das notificações, que correm em paralelo e não se esperam._

Nenhuma seta liga um serviço a outro, nem um serviço ao banco de outro. Os brokers são os únicos
canais entre os serviços.

### 2.3 Componentes do sistema

| Componente | Papel | Situação |
|---|---|---|
| `scheduling-service` | Fonte da verdade das consultas. Emite o JWT, aplica as regras de agenda e grava cada anúncio na mesma transação do fato ([DAS](DAS-agendamento.md)). | 🟢 existe: identidade e emissão do JWT · 🔵 planejado: consultas e anúncios |
| `history-service` | Modelo de leitura alimentado pelo Kafka, consultado por GraphQL. Reconstruível a partir do tópico ([DAS](DAS-historico.md)). | 🟢 existe: verificação do JWT · 🔵 planejado: consumo e GraphQL |
| `notification-service` | Consumidor do RabbitMQ que transforma cada anúncio em avisos e envia os e-mails, com retry e circuit breaker ([DAS](DAS-notificacoes.md)). | 🟢 existe: serviço de pé com o MongoDB · 🔵 planejado: consumo e envio |
| Kafka (KRaft, um nó) | Canal do histórico: ordem por consulta, retenção por compactação, releitura a partir do offset. | 🟢 existe · 🔵 planejado: tópico e DLT |
| Kafka UI | Interface web para ver o tópico, o DLT e o atraso do grupo de consumo (porta 8090). | 🟢 existe |
| RabbitMQ 4 | Canal das notificações: fila durável, confirmação por mensagem, DLQ. Painel na porta 15672. | 🟢 existe · 🔵 planejado: exchange, fila e DLQ |
| `db-scheduling` (PostgreSQL 16) | Usuários, cadastros, consultas, atendimento e caixa de saída. | 🟢 existe · 🔵 planejado: schema (Flyway) |
| `db-history` (PostgreSQL 16) | Três tabelas desnormalizadas do histórico. | 🟢 existe · 🔵 planejado: schema (Flyway) |
| `db-notification` (MongoDB 8) | Notificações e eventos já processados. | 🟢 existe · 🔵 planejado: coleções (Mongock) |
| Mailpit | Servidor SMTP falso com caixa de entrada web (porta 8025). | 🟢 existe |

### 2.4 Sequência: agendar uma consulta

O fluxo que atravessa os três serviços. Todos os passos estão planejados.

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant E as Enfermeiro
    participant AG as agendamento
    participant DA as db-scheduling
    participant KF as Kafka
    participant MQ as RabbitMQ
    participant HI as histórico
    participant NO as notificações
    participant SM as SMTP

    rect rgba(43, 108, 176, 0.12)
        Note over E,SM: PLANEJADO
        E->>AG: 1. POST /api/v1/auth/token (Basic)
        AG-->>E: 2. JWT RS256 (1 h)
        E->>AG: 3. POST /api/v1/appointments (Bearer)
        AG->>DA: 4. consulta + published_event +<br/>2 linhas em event_delivery (uma transação)
        AG-->>E: 5. 201, Location, ETag "1"
        par canal KAFKA
            AG->>KF: 6a. anúncio, chave appointmentId
            AG->>DA: 7a. entrega KAFKA = PUBLISHED
            KF->>HI: 8a. entrega ao grupo history-service
            HI->>HI: 9a. upsert se versão maior;<br/>confirma o offset após o commit
        and canal RABBITMQ
            AG->>MQ: 6b. anúncio, appointment.scheduled
            AG->>DA: 7b. entrega RABBITMQ = PUBLISHED
            MQ->>NO: 8b. entrega de notification.appointments
            NO->>NO: 9b. grava confirmação e lembrete;<br/>ack
            NO->>SM: 10b. e-mail de confirmação
        end
    end
```

_Figura 3 — Agendar: a resposta ao cliente sai no passo 5, antes de qualquer publicação._

- **A resposta não espera os brokers.** Os passos 6 em diante acontecem depois do commit; se um
  broker estiver fora, a entrega daquele canal fica `PENDING` e a varredura do canal a publica
  depois ([seção 3.4](#34-caixa-de-saída-por-canal)).
- **Os dois ramos não se esperam.** Kafka fora atrasa o histórico, não o e-mail; RabbitMQ fora
  atrasa o e-mail, não o histórico.
- **O histórico é eventualmente consistente.** Logo depois do 201, a consulta pode ainda não aparecer
  no GraphQL. Isso está nas premissas da [F5](../../specs/005-historico-graphql/spec.md#assumptions).

### 2.5 Autenticação entre os serviços

| Aspecto | Como é | Onde está decidido |
|---|---|---|
| Quem emite | Só o agendamento, em `POST /api/v1/auth/token`, com HTTP Basic e BCrypt. | [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md), [F1](../../specs/001-autenticacao/spec.md) |
| Formato | JWT RS256, validade de 1 hora. Claims: `sub`, `uid`, `roles` (sem prefixo), `patientId` (só PATIENT), `iss`, `exp`. | ADR-007 |
| Quem verifica | O agendamento e o histórico, como OAuth2 Resource Server. O histórico só tem a **chave pública**: não lê o cadastro de usuários nem chama o agendamento. | ADR-007, [F1 FR-011](../../specs/001-autenticacao/spec.md) |
| Notificações | Sem API de negócio, sem token. Só expõe o Actuator. | [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md) |
| Chaves | Par RSA gerado com OpenSSL fora do repositório; a CI reprova arquivo de chave versionado. | [Constituição, Princípio III](../../.specify/memory/constitution.md) |

### 2.6 Falhas e consistência

| Falha | O que acontece | Quem segura |
|---|---|---|
| Kafka fora do ar | O agendamento segue aceitando consultas; a entrega KAFKA fica `PENDING`. O histórico atrasa; o e-mail não. | Caixa de saída, varredura do canal KAFKA |
| RabbitMQ fora do ar | Idem, invertido: o e-mail atrasa; o histórico não. | Caixa de saída, varredura do canal RABBITMQ |
| `history-service` parado | As mensagens esperam no tópico; ao voltar, o grupo retoma do último offset confirmado. | Offset do grupo de consumo |
| `notification-service` parado | As mensagens esperam na fila durável ([F4 SC-003](../../specs/004-notificacao/spec.md)). | Fila durável |
| SMTP fora do ar | A notificação volta a `PENDING` com o motivo; retry e circuit breaker evitam martelar o servidor. | Resilience4j, estado da notificação |
| Mensagem venenosa | Três tentativas e desvio: DLT no Kafka, DLQ no RabbitMQ. As mensagens seguintes não ficam bloqueadas. | DLT e DLQ |
| Entrega repetida | Ignorada: o histórico compara a `version`; as notificações guardam o `eventId`. | [ADR-010](../adr/ADR-010-consumidores-idempotentes.md) |
| Anúncios fora de ordem | No Kafka não acontece para a mesma consulta (mesma chave, mesma partição); se acontecer por reprocessamento, a `version` descarta o antigo. | Chave `appointmentId`, `version` |
| Banco do histórico perdido | Reconstruído relendo o tópico compactado desde o início ([F5 FR-017](../../specs/005-historico-graphql/spec.md)). | Compactação do tópico |

O sistema não usa transação distribuída: cada serviço confirma a sua transação local, e a
consistência entre eles é eventual. A garantia de entrega é **pelo menos uma vez**, e os consumidores
são idempotentes para que isso tenha o efeito de **exatamente uma vez**.

---

## 3. Mensageria e nomes

O mesmo anúncio sai por dois canais, cada um escolhido pela forma do seu consumidor
([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)): o histórico é uma
**projeção**, que precisa de ordem por consulta e de releitura; as notificações são **tarefas**, que
precisam de confirmação por mensagem, retry e DLQ.

### 3.1 Kafka — histórico

| Item | Valor |
|---|---|
| Broker | `kafka:29092` dentro do compose, `localhost:9092` da máquina; modo KRaft, um nó; criação automática de tópico desligada |
| Tópico | `hospital.appointments.events` — 3 partições, fator de replicação 1 em local, `cleanup.policy=compact` |
| Chave | `appointmentId`: todos os anúncios de uma consulta caem na mesma partição, em ordem |
| Produtor | `scheduling-service`, `acks=all`, `enable.idempotence=true` |
| Consumidor | grupo `history-service`; offset confirmado só depois do commit no banco |
| Falhas | 3 tentativas; depois, `hospital.appointments.events.DLT` |
| Quem cria | Os serviços declaram o tópico e o DLT como `NewTopic` |
| Onde ver | Kafka UI, http://localhost:8090 |
| Situação | 🟢 existe: broker e interface · 🔵 planejado: tópico, DLT, produtor e consumidor |

### 3.2 RabbitMQ — notificações

| Item | Valor |
|---|---|
| Exchange | `hospital.appointments` (topic, durável) |
| Routing keys | `appointment.scheduled`, `appointment.rescheduled`, `appointment.cancelled`, `appointment.completed` |
| Fila | `notification.appointments`, binding `appointment.*`, durável |
| Mensagens com falha | exchange `hospital.appointments.dlx` (direct), fila `notification.appointments.dlq` |
| Consumidor | `notification-service`, ack manual, 3 tentativas com espera crescente, rejeição sem reenfileirar |
| Quem cria | Os serviços declaram a topologia como `@Bean` |
| Onde ver | Painel em http://localhost:15672 |
| Situação | 🟢 existe: broker · 🔵 planejado: exchange, fila, DLX, DLQ, produtor e consumidor |

### 3.3 O anúncio

Um único formato, em JSON, nos dois canais. O exemplo completo está no
[roadmap](../roadmap.md#eventos); aqui ficam só as regras.

| Regra | Por quê |
|---|---|
| O anúncio carrega tudo o que os consumidores exibem: paciente, médico, data, status, motivo, observações, motivo do cancelamento e quem registrou. | Nenhum consumidor pode chamar o agendamento (*event-carried state transfer*). |
| `eventId` (UUID) em todo anúncio. | Deduplicação nas notificações. |
| `version` da consulta em todo anúncio. | O histórico descarta anúncio antigo ou repetido. |
| O contrato é duplicado dentro de cada serviço, sem JAR compartilhado. | Um módulo comum acoplaria os deploys ([Constituição, Princípio IV](../../.specify/memory/constitution.md)). |

| Tipo | Quando | Histórico | Notificações |
|---|---|---|---|
| `APPOINTMENT_SCHEDULED` | Consulta criada | Cria a linha | Confirmação e lembrete de 24 h |
| `APPOINTMENT_RESCHEDULED` | Data ou médico alterados | Atualiza a linha | Aviso de alteração e novo lembrete |
| `APPOINTMENT_CANCELLED` | Cancelamento | Status e motivo do cancelamento | Aviso de cancelamento; cancela o lembrete |
| `APPOINTMENT_COMPLETED` | Atendimento registrado | Status e observações clínicas | Nenhum e-mail ([F4 FR-014](../../specs/004-notificacao/spec.md)) |

### 3.4 Caixa de saída por canal

Gravar no banco e publicar num broker são duas operações que não cabem numa transação só. A caixa de
saída resolve isso no agendamento ([ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md),
[ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)):

```text
transação do caso de uso
  ├── consulta                       o fato
  ├── published_event               o anúncio, uma vez
  └── event_delivery × 2             (evento, KAFKA) e (evento, RABBITMQ), ambos PENDING
após o commit
  └── publica cada entrega no seu broker → PUBLISHED, com delivered_at
varredura de cada canal (agendada)
  └── reenvia o que ficou PENDING; no Kafka, em ordem de occurred_at
```

- **Uma linha por canal** faz com que um broker fora do ar não segure o outro e que cada canal
  receba o anúncio exatamente uma vez a partir da caixa de saída ([F2 FR-010](../../specs/002-agendar-consulta/spec.md)).
- **Varredura a cada 5 s** por canal, sem limite de tentativas: uma entrega nunca é abandonada
  ([parâmetros](#73-parâmetros-fixados)).

---

## 4. Atributos de qualidade

- **Segurança**
  - Senha só em BCrypt; chave privada fora do repositório, conferida na CI (RNF1).
  - Autorização por perfil em cada operação; o paciente só lê o próprio histórico, conferido pelo
    `patientId` do token ([F5 FR-006](../../specs/005-historico-graphql/spec.md)).
  - Nenhum alerta alto no OWASP ZAP baseline ([F6 SC-005](../../specs/006-operabilidade/spec.md)).
  - Os brokers e os bancos usam credenciais de desenvolvimento e trafegam sem TLS: aceitável só no
    ambiente local ([seção 8](#8-riscos-e-pontos-de-atenção)).
- **Confiabilidade e resiliência**
  - Caixa de saída por canal, mensagens e tópico duráveis, consumidores idempotentes, DLT e DLQ
    ([seção 2.6](#26-falhas-e-consistência)).
  - A queda de qualquer consumidor ou broker não impede o agendamento (Constituição, Princípio V).
  - Retry e circuit breaker no envio de e-mail.
- **Desempenho e escalabilidade**
  - Metas com número nas specs: e-mail na caixa de entrada em menos de 10 s depois de agendar
    ([F4 SC-001](../../specs/004-notificacao/spec.md)); consulta filtrada ao histórico em menos de
    1 s para um paciente com até 500 atendimentos ([F5 SC-006](../../specs/005-historico-graphql/spec.md));
    no máximo 2 consultas ao banco para uma lista de 50 itens com o médico ([F5 SC-004](../../specs/005-historico-graphql/spec.md)).
  - O tópico tem 3 partições: até 3 instâncias do histórico podem consumir em paralelo sem perder a
    ordem por consulta. A fila das notificações aceita consumidores concorrentes.
  - Volume esperado, p95/p99 por operação e capacidade: _A definir com stakeholders._
- **Manutenibilidade**
  - Uma arquitetura por serviço, verificada por regras ArchUnit que quebram o build
    ([Constituição, Princípio VI](../../.specify/memory/constitution.md), RNF7).
  - Todo critério de aceite tem teste automatizado com o código do critério no nome.
- **Observabilidade**
  - Actuator com `health`, `info` e `prometheus` nos três serviços; a saúde inclui o banco e o broker
    de cada um (RNF4, [F6](../../specs/006-operabilidade/spec.md)).
  - Logs com `appointmentId` e `eventId` nas três pontas, para seguir um fluxo de ponta a ponta.
- **Disponibilidade**
  - SLA, RTO e RPO: _A definir com stakeholders._ Em local, Kafka e RabbitMQ rodam com um nó e sem
    replicação.

---

## 5. Persistência

Um banco por serviço, sem acesso cruzado e sem credencial compartilhada
([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)). O modelo completo, com as
imagens de cada versão, está em [`docs/db/`](../db/README.md).

| Banco | Serviço | Tecnologia | Conteúdo | Migrações | Situação |
|---|---|---|---|---|---|
| `db-scheduling` | agendamento | PostgreSQL 16, porta 5433 | `role`, `user_account`, `user_role`, `patient`, `doctor`, `nurse`, `appointment`, `encounter`, `published_event`, `event_delivery` | Flyway `V1` a `V3` | 🟢 existe: contêiner e `V1` (identidade e cadastros) · 🔵 planejado: `V2` e `V3` |
| `db-history` | histórico | PostgreSQL 16, porta 5435 | `patient_history`, `doctor_history`, `appointment_history` | Flyway `V1` | 🟢 existe: contêiner · 🔵 planejado: schema |
| `db-notification` | notificações | MongoDB 8, porta 27017 | coleções `notification` e `processed_event` | Mongock | 🟢 existe: contêiner · 🔵 planejado: coleções |

![Modelo final: três bancos](../db/images/v4-modelo-final.svg)

_Figura 4 — Os três bancos e o que cada um guarda. Fonte: [`v4-modelo-final.dbml`](../db/v4-modelo-final.dbml)._

- **Fronteira sem chave estrangeira.** Entre bancos não há referência física: o histórico e as
  notificações guardam cópias, atualizadas pelos anúncios.
- **Fonte da verdade.** O agendamento. O histórico pode ser reconstruído pelo tópico; as notificações
  já enviadas não são reconstruídas (e-mail não se desenvia).
- **Retenção.** `processed_event` expira em 30 dias por TTL; o tópico guarda o último anúncio de
  cada consulta enquanto ela existir. Política de retenção de dados pessoais e de backup:
  _A definir com stakeholders._

---

## 6. Infraestrutura, entrega e observabilidade

| Item | Como é hoje | Situação |
|---|---|---|
| Ambiente local | [`docker-compose.yml`](../../docker-compose.yml): os três serviços, construídos pelos alvos do [`Dockerfile`](../../Dockerfile) no perfil `local`, e `kafka`, `kafka-ui`, `rabbitmq`, `mailpit`, `db-scheduling`, `db-history`, `db-notification`. A chave privada é montada só no agendamento e a pública só no histórico. | 🟢 existe |
| Build | Maven multi-módulo: o pai fixa versões e agrega `scheduling-service`, `history-service` e `notification-service`. Java 21, Spring Boot 4.2.0 ([ADR-012](../adr/ADR-012-spring-boot-4-2.md)). | 🟢 existe |
| CI | GitHub Actions a cada push: `./mvnw verify` e verificação de que nenhuma chave foi versionada. | 🟢 existe |
| Segurança na CI | OWASP ZAP baseline contra o ambiente local ([F6](../../specs/006-operabilidade/spec.md)). | 🔵 planejado |
| Observabilidade | Actuator e Micrometer Prometheus em cada serviço; Kafka UI, painel do RabbitMQ e Mailpit para inspeção. | 🟢 existe: painéis e Actuator (aberto só no perfil `local`) · 🔵 planejado: métricas e saúde dos brokers (Sprint 5) |
| Implantação fora da máquina local | Não faz parte da entrega. | Fora do escopo |

Portas do ambiente local:

| Componente | Porta |
|---|---|
| scheduling-service · notification-service · history-service | 8081 · 8082 · 8083 |
| Kafka (cliente) · Kafka UI | 9092 · 8090 |
| RabbitMQ (AMQP) · painel | 5672 · 15672 |
| Mailpit (SMTP) · caixa de entrada | 1025 · 8025 |
| PostgreSQL agendamento · PostgreSQL histórico · MongoDB | 5433 · 5435 · 27017 |

---

## 7. Situação da implementação

### 7.1 Existe

| Item | Onde | Situação |
|---|---|---|
| Constituição 3.0.0, specs F1 a F6, roadmap e 18 ADRs | `.specify/`, `specs/`, `docs/` | 🟢 existe |
| Referências: aulas, projetos de referência e normas | [`docs/referencias/`](../referencias/README.md) | 🟢 existe |
| Modelo de dados em quatro versões, com imagens | [`docs/db/`](../db/README.md) | 🟢 existe |
| Arquitetura de cada serviço, DAS e C4 dos níveis 1 a 3 | [`docs/arquitetura/`](../arquitetura/README.md), `docs/DAS/`, [`docs/c4/`](../c4/) | 🟢 existe |
| Três módulos Maven com as dependências da stack e os pacotes documentados | `scheduling-service/`, `history-service/`, `notification-service/` | 🟢 existe · 🔵 planejado: funcionalidades de F2 a F6 |
| Autenticação e perfis (F1): emissão do JWT no agendamento, verificação no histórico, testes `F1_CA1` a `F1_CA14` | [`specs/001-autenticacao`](../../specs/001-autenticacao/spec.md), [relatório da Sprint 1](../sprints/sprint-1-relatorio.md) | 🟢 existe |
| Regras ArchUnit de cada serviço (57 no total), verdes em `mvn verify` | `src/test/java/.../architecture` | 🟢 existe |
| Imagem de cada serviço e ambiente local completo: serviços, bancos, Kafka, Kafka UI, RabbitMQ, Mailpit | `Dockerfile`, `docker-compose.yml` | 🟢 existe — subida completa ensaiada na Sprint 1 |
| Collection do Postman com uma requisição por situação dos endpoints de hoje e um print de cada resposta ([ADR-017](../adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)) | [`postman/`](../../postman/README.md) | 🟢 existe · 🔵 planejado: os endpoints de F2 a F5 |
| Esteira de CI | `.github/workflows/ci.yml` | 🟢 existe |

### 7.2 Planejado

Pelas sprints do [roadmap](../roadmap.md):

1. **Sprint 2 — agendamento (F2, F3):** domínio, casos de uso, REST, caixa de saída com os dois
   publicadores e as duas varreduras.
2. **Sprint 3 — notificações (F4):** topologia RabbitMQ, listener, MongoDB, lembretes, Resilience4j.
3. **Sprint 4 — histórico (F5):** tópico e DLT, listener Kafka, upsert por versão, GraphQL com
   `@BatchMapping`, teste de reconstrução.
4. **Sprint 5 — resiliência e observabilidade (F6, parte 1):** métricas, saúde com o broker, logs
   correlacionados, expurgo da caixa de saída, procedimentos de reprocessamento.
5. **Sprint 6 — entrega (F6, parte 2):** conferência final da collection, OWASP ZAP, README final, ensaio em máquina limpa.

### 7.3 Parâmetros fixados

Caixa de saída (agendamento):

| Parâmetro | Valor |
|---|---|
| Varredura de cada canal | a cada 5 s, lote de até 100 entregas `PENDING`, em ordem de `occurred_at` |
| Limite de tentativas por entrega | nenhum: uma entrega nunca é abandonada; da 10.ª tentativa em diante, log `WARN` e métrica de entregas atrasadas (Sprint 5) |
| Retenção | entregas `PUBLISHED` há mais de 7 dias são expurgadas por uma tarefa diária (Sprint 5); o estado continua no tópico compactado e no histórico |

Canal do histórico (Kafka):

| Parâmetro | Valor |
|---|---|
| Tentativas no listener | 3, com espera de 1 s, 2 s e 4 s; esgotadas, a mensagem vai para `hospital.appointments.events.DLT` |
| Confirmação do offset | manual, depois do commit no banco (`enable-auto-commit: false`) |
| Reprocessamento da DLT | manual e documentado no README (Sprint 5): republicar pelo Kafka UI depois de corrigir a causa |

Canal das notificações (RabbitMQ) e envio:

| Parâmetro | Valor |
|---|---|
| Tentativas no listener | 3, com espera de 1 s, 2 s e 4 s; esgotadas, rejeição sem reenfileirar → `notification.appointments.dlq` |
| Envio de e-mail | timeout de 5 s; `Retry` do Resilience4j com até 2 repetições e espera de 2 s |
| Circuit breaker do SMTP | janela deslizante de 10 chamadas; abre com 50 % de falha; 30 s aberto; 3 chamadas de prova |
| Tentativas de envio por notificação | 3 ciclos do agendador (um por minuto); na terceira falha, `FAILED` com o motivo |
| Reprocessamento da DLQ | manual e documentado no README (Sprint 5): mover as mensagens no painel do RabbitMQ |

### 7.4 Pendências

| Pendência | Por que importa |
|---|---|
| Ensaio de `docker compose up --build` numa máquina limpa. | A subida real foi ensaiada na Sprint 1, mas numa máquina com imagens e cache do Maven já presentes (RNF2); o ensaio limpo fica para a Sprint 6. |
| Uso de dois brokers frente ao enunciado ("RabbitMQ ou Kafka"). | Justificado no ADR-006; vale confirmar com a avaliação que os dois são aceitos. |

---

## 8. Riscos e pontos de atenção

- **Dois brokers para operar.** Mais um contêiner, mais uma configuração, mais um ponto de falha no
  ambiente do avaliador. Mitigação: o compose sobe tudo com um comando, e a saúde de cada serviço
  mostra o broker que ele usa.
- **Consistência eventual visível.** Uma leitura do histórico logo depois de agendar pode não trazer
  a consulta. Documentado no README e nas premissas da F5; não é defeito.
- **Dados pessoais retidos no tópico.** O anúncio leva nome e e-mail do paciente, e o tópico
  compactado guarda o último anúncio de cada consulta sem prazo. Apagar um paciente exigiria publicar
  um *tombstone* (valor nulo) para cada consulta dele. Política de LGPD: _A definir com stakeholders._
- **Um nó, sem replicação.** Kafka e RabbitMQ em local não sobrevivem à perda do volume. Aceitável no
  escopo; qualquer ambiente compartilhado exigiria réplicas.
- **Ordem depende da chave.** Se o produtor publicar sem `appointmentId` como chave, a ordem por consulta
  se perde. Mitigação: teste de integração do produtor e o descarte por `version` no consumidor.
- **Contrato duplicado.** Três cópias do `AppointmentAnnouncement` podem divergir. Mitigação: o contrato é
  documentado num só lugar (roadmap) e cada consumidor testa a desserialização com o exemplo dele.
- **Credenciais e tráfego sem TLS.** Senhas padrão (`guest` no RabbitMQ, `app` nos bancos) e conexões em texto puro só
  valem em local; os valores vêm do `.env`.

---

## 9. Governança e referências

**Decisões (ADRs).** Índice completo em [`docs/adr/`](../adr/README.md).

| ADR | Decisão | Status |
|---|---|---|
| [ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md) | Três serviços, com as responsabilidades que o enunciado separa | Aceita |
| [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) | Arquitetura Limpa no agendamento | Aceita |
| [ADR-003](../adr/ADR-003-camadas-no-historico.md) | Arquitetura em camadas, com GraphQL, no histórico | Aceita |
| [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md) | Camadas, sem API de negócio, nas notificações | Aceita |
| [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) | REST no agendamento, GraphQL somente no histórico | Aceita |
| [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | Kafka para o histórico, RabbitMQ para as notificações | Aceita |
| [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) | JWT RS256 emitido pelo agendamento e verificado pelo histórico | Aceita |
| [ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md) | Histórico como modelo de leitura alimentado por eventos | Aceita |
| [ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) | Caixa de saída transacional e publicação após o commit | Aceita |
| [ADR-010](../adr/ADR-010-consumidores-idempotentes.md) | Consumidores idempotentes | Aceita |
| [ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md) | Interpretação das permissões do enunciado | Aceita |
| [ADR-012](../adr/ADR-012-spring-boot-4-2.md) | Spring Boot 4.2.0 e Java 21 | Aceita |
| [ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) | Perfis por tabela de papéis, cadastro por tipo de pessoa, autoria por referência | Aceita |
| [ADR-014](../adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) | Notificação tipada e atendimento em tabela própria | Aceita |
| [ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) | Um banco por serviço, MongoDB nas notificações | Aceita |

**Diagramas C4** (fonte editável em draw.io): [contexto](../c4/contexto.drawio),
[contêineres](../c4/containers.drawio), componentes do [agendamento](../c4/componentes-agendamento.drawio),
do [histórico](../c4/componentes-historico.drawio) e das [notificações](../c4/componentes-notificacoes.drawio).

**Referências**

- [Constituição do projeto](../../.specify/memory/constitution.md) e [índice das specs](../../specs/constitution.md);
- [Roadmap](../roadmap.md): contratos REST, GraphQL e de eventos, sprints e requisitos não funcionais;
- [Arquitetura de cada serviço](../arquitetura/README.md) e [modelo de dados](../db/README.md);
- [Referências](../referencias/README.md): aulas da Pós-Tech, projetos de referência e normas;
- [Auditoria da concepção](../auditoria/auditoria-da-concepcao.md);
- [README](../../README.md): como subir, portas e a interpretação das permissões.

---

## 10. Histórico

| Data | Versão | Alteração | Autor |
|---|---|---|---|
| 16/12/2026 | 0.1 | Criação do documento: três serviços, dois canais de mensagens (ADR-006), caixa de saída por canal, C4 dos níveis 1 a 3. | Felipe Dias Mac Dowell |
| 16/12/2026 | 0.2 | Referências às aulas da Pós-Tech e aos projetos guardados em `docs/referencias`. | Felipe Dias Mac Dowell |
| 18/12/2026 | 1.0 | Versão final para a Sprint 1: resumo para o arquiteto, parâmetros fixados e situação com os esqueletos e as regras ArchUnit da Sprint 0. | Felipe Dias Mac Dowell |
| 19/12/2026 | 1.1 | Situação ao fim da Sprint 1: F1 entregue, três serviços no compose com a subida ensaiada, 57 regras ArchUnit; collection do Postman antecipada e ADR-016 e ADR-017. | Felipe Dias Mac Dowell |
| 19/12/2026 | 1.2 | Código em inglês (ADR-018): serviços, pacotes, tabelas, propriedades e campos do contrato renomeados; os nomes citados aqui seguem o glossário do ADR. | Felipe Dias Mac Dowell |
