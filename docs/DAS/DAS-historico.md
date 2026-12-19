# DAS — Serviço de histórico

**DAS · Documento de Arquitetura de Software · `historico-service`**

Como o histórico de consultas é mantido como cópia de leitura alimentada pelo Kafka, e como é
consultado por GraphQL sem nunca chamar o agendamento.

| Campo | Valor |
|---|---|
| **Autor** | Felipe Dias Mac Dowell |
| **Versão** | 1.1 — situação ao fim da Sprint 1, 19/12/2026 |
| **Sistema** | `historico-service`, um dos três serviços do [sistema hospitalar](DAS-sistema-distribuido.md): o "serviço opcional" do enunciado |
| **Escopo** | O consumo dos anúncios pelo Kafka, a atualização da cópia de leitura, a reconstrução a partir do tópico, a API GraphQL de leitura, a verificação do token e o banco do serviço. A produção dos anúncios está no [DAS do agendamento](DAS-agendamento.md). |
| **Situação** | Em construção — a verificação do token existe (Sprint 1, F1); consumo e GraphQL na Sprint 4. |

**Legenda da situação.** O documento usa só dois status, nas tabelas e nos diagramas:

- 🟢 **existe** — já está no repositório e funciona hoje.
- 🔵 **planejado** — ainda vai ser feito.

Quando algo já existe mas vai ganhar uma parte nova, a situação mostra os dois, cada um com a sua cor:
🟢 existe · 🔵 planejado: _a parte nova_.

## Resumo para o arquiteto

| Tema | Decisão |
|---|---|
| Papel | Cópia de leitura das consultas, exposta só por GraphQL de leitura ([ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md)). |
| Arquitetura | Camadas: `controller` e `messaging` → `service` → `repository` ([ADR-003](../adr/ADR-003-camadas-no-historico.md)). |
| Entrada | Kafka, grupo `historico-service`, offset confirmado depois do commit; 3 tentativas (1, 2 e 4 s) e depois `.DLT` ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)). |
| Escrita | Upsert por consulta com descarte por versão; reconstrução voltando o offset ao início (F5 FR-017). |
| Leitura | `historicoPaciente` e `minhasConsultas`, `@BatchMapping` contra N+1; o paciente só vê as próprias consultas, pelo token. |
| Prova em build | 15 regras ArchUnit (`ArchitectureTest`), entre elas `historico_nao_conhece_usuarios`; testes `F1_CA7` a `F1_CA10`. |
| Em aberto | Atraso aceitável entre agendamento e histórico: a definir com stakeholders. |

## Sumário

- [Resumo para o arquiteto](#resumo-para-o-arquiteto)
- [1. Visão geral](#1-visão-geral)
- [2. Visão arquitetural](#2-visão-arquitetural)
  - [2.1 Lugar no sistema](#21-lugar-no-sistema)
  - [2.2 Componentes (C4 nível 3)](#22-componentes-c4-nível-3)
  - [2.3 API GraphQL](#23-api-graphql)
  - [2.4 Sequência: aplicar um anúncio](#24-sequência-aplicar-um-anúncio)
  - [2.5 Sequência: consultar o histórico](#25-sequência-consultar-o-histórico)
  - [2.6 Reconstrução a partir do tópico](#26-reconstrução-a-partir-do-tópico)
- [3. Mensageria e nomes](#3-mensageria-e-nomes)
- [4. Atributos de qualidade](#4-atributos-de-qualidade)
- [5. Persistência](#5-persistência)
- [6. Situação da implementação](#6-situação-da-implementação)
- [7. Riscos e pontos de atenção](#7-riscos-e-pontos-de-atenção)
- [8. Governança e referências](#8-governança-e-referências)
- [9. Histórico](#9-histórico)

---

## 1. Visão geral

O enunciado pede que o histórico de consultas seja armazenado e disponibilizado por GraphQL. Aqui ele
é um **modelo de leitura**: uma cópia desnormalizada, desenhada para as perguntas da F5, escrita só
pelos anúncios do agendamento e lida só pela API GraphQL
([ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md)). Não há regra de negócio com
invariantes a proteger: o serviço filtra, pagina e autoriza. Por isso ele usa **arquitetura em
camadas** ([ADR-003](../adr/ADR-003-camadas-no-historico.md)), e não a Arquitetura Limpa do
agendamento.

Os anúncios chegam pelo **Kafka** porque o histórico é uma projeção: precisa receber os anúncios de
uma consulta na ordem em que aconteceram e poder ser refeito relendo o passado
([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)).

Especificação: [F5 — histórico GraphQL](../../specs/005-historico-graphql/spec.md); a verificação do
token vem da [F1](../../specs/001-autenticacao/spec.md).

### Escopo

**Dentro do escopo**

- Consumir `hospital.consultas.eventos` e manter uma linha por consulta, descartando versão antiga.
- Consultar o histórico de um paciente por período (todas, futuras, passadas), paginado e ordenado.
- "Minhas consultas" para o paciente, sem identificação no argumento.
- Verificar o JWT só com a chave pública do agendamento.
- Reconstruir o banco relendo o tópico.

**Fora do escopo**

- Qualquer escrita por API: não há `Mutation` ([F5 FR-016](../../specs/005-historico-graphql/spec.md)).
- Chamar o agendamento ou ler o banco dele ([F5 FR-010](../../specs/005-historico-graphql/spec.md)).
- Consultas por médico ou relatórios agregados.

### Quem pode o quê

| Perfil | `historicoPaciente(pacienteId, ...)` | `minhasConsultas(...)` |
|---|---|---|
| MEDICO, ENFERMEIRO | qualquer paciente | não se aplica |
| PACIENTE | só com o `pacienteId` do próprio token; outro → `FORBIDDEN` | o próprio histórico, lido do token |

A identificação usada na decisão é sempre a do token, nunca a do argumento
([F5 FR-007](../../specs/005-historico-graphql/spec.md)).

---

## 2. Visão arquitetural

### 2.1 Lugar no sistema

```mermaid
flowchart LR
  pessoas([Médico, Enfermeiro e Paciente])
  kf{{"Kafka · hospital.consultas.eventos<br/>compactado, chave consultaId"}}
  dlt{{"hospital.consultas.eventos.DLT"}}
  hi["historico-service :8083"]
  db[("db-historico · PostgreSQL :5435")]
  pessoas -- "POST /graphql · JWT" --> hi
  kf -- "grupo historico-service" --> hi
  hi -. "após 3 falhas" .-> dlt
  hi -- "JDBC" --> db
```

_Figura 1 — Duas entradas (GraphQL e Kafka), um banco. Nenhuma chamada ao agendamento._

### 2.2 Componentes (C4 nível 3)

Fonte editável: [`docs/c4/componentes-historico.drawio`](../c4/componentes-historico.drawio).
Detalhe dos pacotes, fluxos e regras ArchUnit: [`docs/arquitetura/historico-camadas.md`](../arquitetura/historico-camadas.md).

```mermaid
flowchart TB
  subgraph APRES["Apresentação — controller, messaging"]
    gql["HistoricoGraphQlController<br/>@QueryMapping, @BatchMapping"]
    lis["ConsultaAnuncioListener<br/>@KafkaListener"]
    seg["SecurityConfig, AcessoPaciente"]
    err["GraphQlExceptionResolver"]
  end
  subgraph SERV["Serviço — service, mapper"]
    hs["HistoricoService"]
    as["AtualizacaoHistoricoService<br/>@Transactional"]
    map["HistoricoMapper"]
  end
  subgraph PERS["Persistência — repository, entity"]
    rep["Repositórios Spring Data JPA"]
    ent["ConsultaHistorico, PacienteHistorico,<br/>MedicoHistorico"]
  end
  gql --> hs --> rep
  lis --> as --> rep
  hs --> map
  gql -.-> seg
  rep --> ent
```

_Figura 2 — Três camadas, duas entradas na de apresentação. Cada camada só chama a de baixo._

| Componente | Camada | Papel | Situação |
|---|---|---|---|
| `HistoricoGraphQlController` | apresentação | `historicoPaciente`, `minhasConsultas` e o `@BatchMapping` do médico; valida, autoriza e delega. | 🔵 planejado |
| `ConsultaAnuncioListener` | apresentação | `@KafkaListener` do grupo `historico-service`; desserializa e delega. | 🔵 planejado |
| `SecurityConfig`, `AcessoPaciente` | apresentação | Resource Server só com a chave pública; regra do paciente. | 🟢 existe: `SecurityConfig` · 🔵 planejado: `AcessoPaciente` |
| `GraphQlExceptionResolver` | apresentação | `BAD_REQUEST`, `FORBIDDEN`, `NOT_FOUND`, sem rastro de pilha. | 🔵 planejado |
| `HistoricoService` | serviço | Período, ordem, paginação, acesso do paciente. | 🔵 planejado |
| `AtualizacaoHistoricoService` | serviço | Upsert por consulta, descarte por versão, numa transação. | 🔵 planejado |
| `HistoricoMapper` | serviço | Entidade → DTO, escrito à mão. | 🔵 planejado |
| Repositórios e entidades | persistência | Spring Data JPA sobre as três tabelas. | 🔵 planejado |
| `KafkaConfig` | config | Tópico compactado e DLT como `NewTopic`, retry do listener. | 🔵 planejado |

### 2.3 API GraphQL

Schema completo no [roadmap](../roadmap.md#graphql-do-histórico). Um único endpoint, `POST /graphql`;
GraphiQL ligado só em ambiente local.

| Query | Argumentos | Devolve |
|---|---|---|
| `historicoPaciente` | `pacienteId`, `periodo` (TODAS, FUTURAS, PASSADAS; padrão TODAS), `pagina` (padrão 0), `tamanho` (padrão 20, máximo 100) | `PaginaHistorico`: itens, total, página, se há próxima |
| `minhasConsultas` | `periodo` (padrão FUTURAS) | lista de `ConsultaHistorico` do paciente do token |

| Regra | Origem |
|---|---|
| "Futuras" em ordem da mais próxima para a mais distante; os outros filtros, da mais recente para a mais antiga. | [F5 FR-003](../../specs/005-historico-graphql/spec.md) |
| `medico` de cada item resolvido em lote: no máximo 2 consultas ao banco para 50 itens. | [F5 FR-014, SC-004](../../specs/005-historico-graphql/spec.md) |
| Observações clínicas só aparecem em consulta realizada; motivo do cancelamento, só em cancelada. | [F5 FR-004](../../specs/005-historico-graphql/spec.md) |
| Erros com código padronizado e sem rastro de pilha. | [F5 FR-015](../../specs/005-historico-graphql/spec.md) |

### 2.4 Sequência: aplicar um anúncio

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant KF as Kafka<br/>hospital.consultas.eventos
    participant L as ConsultaAnuncioListener
    participant S as AtualizacaoHistoricoService
    participant DB as db-historico
    participant DLT as DLT

    rect rgba(43, 108, 176, 0.12)
        Note over KF,DLT: PLANEJADO
        KF->>L: 1. anúncio (chave consultaId)
        L->>S: 2. aplicar(anuncio)
        S->>DB: 3. upsert paciente_historico e medico_historico
        S->>DB: 4. INSERT ... ON CONFLICT (consulta_id) DO UPDATE<br/>WHERE consulta_historico.versao < EXCLUDED.versao
        alt versão menor ou igual à registrada
            DB-->>S: nenhuma linha alterada — descartado
        end
        S-->>L: 5. commit
        L->>KF: 6. confirma o offset
        alt exceção
            L->>L: até 3 tentativas
            L->>DLT: publica na DLT e confirma o offset
        end
    end
```

_Figura 3 — O offset só é confirmado depois do commit. Se o serviço cair entre os passos 5 e 6, o
anúncio volta, e o passo 4 o descarta._

- **Idempotência numa instrução só.** O `WHERE versao <` do upsert decide no banco, sem ler antes, e
  serve tanto para entrega repetida quanto para anúncio fora de ordem
  ([ADR-010](../adr/ADR-010-consumidores-idempotentes.md)).
- **Mensagem venenosa não para a partição.** Depois das tentativas, ela vai para a DLT e o consumo
  segue com a próxima.
- **Ordem.** Anúncios da mesma consulta ficam na mesma partição e chegam na ordem de publicação.

### 2.5 Sequência: consultar o histórico

```mermaid
%%{init: {"sequence": {"actorMargin": 30, "width": 110}}}%%
sequenceDiagram
    participant P as Paciente
    participant C as HistoricoGraphQlController
    participant H as HistoricoService
    participant DB as db-historico

    rect rgba(43, 108, 176, 0.12)
        Note over P,DB: PLANEJADO
        P->>C: 1. POST /graphql — minhasConsultas(periodo: FUTURAS) { dataHora medico { nome } }
        C->>C: 2. JWT verificado com a chave pública
        C->>H: 3. pacienteId lido do token
        H->>DB: 4. consultas futuras do paciente (ix_historico_paciente_data)
        DB-->>H: itens
        H-->>C: 5. DTOs pelo HistoricoMapper
        C->>DB: 6. @BatchMapping — todos os médicos da lista numa consulta
        C-->>P: 7. só os campos pedidos
    end
```

_Figura 4 — Duas consultas ao banco, qualquer que seja o tamanho da lista._

### 2.6 Reconstrução a partir do tópico

O tópico compactado guarda, para cada consulta, ao menos o último anúncio. Como cada anúncio carrega
o estado completo da consulta, isso basta para refazer o banco
([F5 FR-017, CA17](../../specs/005-historico-graphql/spec.md)):

1. Parar o serviço (ou o grupo de consumo).
2. Apagar as tabelas do histórico, ou o volume do banco.
3. Voltar o offset do grupo `historico-service` para o início
   (`kafka-consumer-groups.sh --reset-offsets --to-earliest`).
4. Subir o serviço: o listener relê o tópico e o upsert por versão reconstrói uma linha por consulta.

O mesmo procedimento serve para mudar o schema do histórico sem migração de dados: nova tabela, offset
no início, releitura. Ele é testado com Testcontainers na Sprint 4.

---

## 3. Mensageria e nomes

O histórico só **consome**. O lado de quem produz está no [DAS do agendamento](DAS-agendamento.md#3-mensageria-e-nomes).

| Item | Valor |
|---|---|
| Tópico | `hospital.consultas.eventos` — 3 partições, `cleanup.policy=compact` |
| Grupo de consumo | `historico-service` |
| Desserialização | JSON para o `ConsultaAnuncio` próprio do serviço (contrato duplicado, sem JAR comum) |
| Confirmação | Offset confirmado depois do commit no banco (ack manual por registro) |
| Tentativas | 3, com espera entre elas |
| Mensagens mortas | `hospital.consultas.eventos.DLT`, inspecionável na Kafka UI (http://localhost:8090) |
| Paralelismo | Até 3 consumidores no grupo (uma partição cada) |
| Conexão | `kafka:29092` no compose, `localhost:9092` fora dele |
| Situação | 🟢 existe: broker e interface · 🔵 planejado: tópico, DLT e listener |

---

## 4. Atributos de qualidade

- **Segurança**
  - Toda query exige token válido; o serviço só conhece a chave pública
    ([F5 FR-009, FR-013](../../specs/005-historico-graphql/spec.md)).
  - Paciente lendo histórico alheio é recusado em 100% dos casos ([F5 SC-002](../../specs/005-historico-graphql/spec.md)).
  - Entidades JPA nunca saem pela API: só DTOs.
- **Confiabilidade**
  - Uma linha por consulta depois de qualquer sequência de anúncios ([F5 SC-003](../../specs/005-historico-graphql/spec.md)).
  - Serviço parado não perde anúncio: o grupo retoma do último offset confirmado.
  - Banco perdido é reconstruível (RNF8).
- **Desempenho**
  - Consulta filtrada em menos de 1 s para um paciente com até 500 atendimentos
    ([F5 SC-006](../../specs/005-historico-graphql/spec.md)), pelo índice `(paciente_id, data_hora)`.
  - Sem N+1: no máximo 2 consultas ao banco para uma lista de 50 itens com o médico
    ([F5 SC-004](../../specs/005-historico-graphql/spec.md)).
  - Atraso aceitável entre o agendamento e o histórico: _A definir com stakeholders._ É consistência
    eventual, e a F5 o documenta.
- **Manutenibilidade**
  - Cinco regras ArchUnit no build: Controller e Messaging → Service → Repository; apresentação não
    toca `repository` nem `entity`; `entity` não depende de `dto`, `controller`, `messaging` nem
    `mapper`; `repository` só interfaces; `@Transactional` só em `service`.
- **Observabilidade**
  - Actuator com a saúde do banco e do Kafka; métrica de atraso do grupo de consumo (*consumer lag*);
    logs com `consultaId` e `eventId`.

---

## 5. Persistência

PostgreSQL 16, banco `historico`, porta 5435 em local, migração única
`V1__historico_de_consultas.sql`. Modelo e decisões em [`docs/db/`](../db/README.md#por-que-o-histórico-tem-três-tabelas-e-não-uma).

| Tabela | Uma linha por | Observação |
|---|---|---|
| `consulta_historico` | consulta | `versao` e `ultimo_evento_id` para o descarte; `observacoes` e `motivo_cancelamento` chegam pelos anúncios. Índices `(paciente_id, data_hora)`, `(paciente_id, status)` e `(medico_id)`. |
| `paciente_historico` | paciente | Nome como chegou no último anúncio; o e-mail não é guardado aqui. |
| `medico_historico` | médico | Nome e especialidade; é a tabela que o `@BatchMapping` lê. |

- **Toda coluna tem fonte no anúncio**: nada é preenchido por consulta ao agendamento.
- **Por que PostgreSQL** e não MongoDB, Cassandra ou OpenSearch: as consultas são por paciente e
  período, com paginação e uma junção pequena com o médico; o upsert condicional por versão é uma
  instrução só; o volume cabe com folga num índice B-tree
  ([ADR-015, alternativas](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md#alternativas-consideradas)).
- **Backup**: dispensável para a recuperação de dados, que vem do tópico; política formal:
  _A definir com stakeholders._

---

## 6. Situação da implementação

### 6.1 Existe

| Item | Onde | Situação |
|---|---|---|
| Spec F5 com critérios de aceite, inclusive a reconstrução (CA17) | `specs/005-historico-graphql` | 🟢 existe |
| Modelo de dados das três tabelas | `docs/db/v4-modelo-final.dbml` | 🟢 existe |
| Módulo com as dependências (web, GraphQL, JPA, Flyway, Security, Kafka, Actuator) | `historico-service/pom.xml` | 🟢 existe |
| Pacotes das camadas com `package-info` e classe de aplicação | `historico-service/src/main/java` | 🟢 existe · 🔵 planejado: classes de cada sprint |
| Verificação do token (F1): Resource Server com a chave pública, validação de `exp` e `iss`, 401 e 403 em `ProblemDetail`; não sobe sem a chave | `historico-service/src/main/java/.../security` | 🟢 existe |
| Testes `F1_CA7` a `F1_CA10` e de contexto com Testcontainers | `historico-service/src/test/java` | 🟢 existe |
| 15 regras ArchUnit | `ArchitectureTest` | 🟢 existe |
| Imagem do serviço e bloco no compose, com a chave pública montada só aqui | `Dockerfile` (alvo `historico`), `docker-compose.yml` | 🟢 existe |
| Banco `db-historico`, Kafka e Kafka UI | `docker-compose.yml` | 🟢 existe · 🔵 planejado: schema, tópico e DLT |

### 6.2 Planejado

1. **Sprint 4:** `V1`, entidades e repositórios; tópico e DLT como `NewTopic`; `ConsultaAnuncioListener`
   e `AtualizacaoHistoricoService`; `HistoricoGraphQlController` com `@BatchMapping`;
   `GraphQlExceptionResolver`; testes com `HttpGraphQlTester` e Testcontainers PostgreSQL e Kafka;
   teste de reconstrução.
2. **Sprint 5:** métrica de *consumer lag*, saúde do Kafka e procedimento de reprocessamento da DLT.

### 6.3 Parâmetros fixados

| Parâmetro | Valor |
|---|---|
| Tentativas no listener | 3, com espera de 1 s, 2 s e 4 s; esgotadas, a mensagem vai para `hospital.consultas.eventos.DLT` |
| Confirmação do offset | manual, depois do commit no banco (`enable-auto-commit: false`) |
| Reprocessamento da DLT | manual e documentado no README (Sprint 5): republicar pelo Kafka UI depois de corrigir a causa |

---

## 7. Riscos e pontos de atenção

- **Consistência eventual.** A consulta recém-agendada pode demorar a aparecer, e mais ainda se o
  Kafka estiver fora. É esperado; o README avisa.
- **Partição parada por retry.** Enquanto uma mensagem é tentada de novo, as seguintes da mesma
  partição esperam. Com 3 tentativas curtas, o atraso é limitado; esperas longas devem ir para tópico
  de retry, não para o listener.
- **Compactação não é instantânea.** O tópico pode ter vários anúncios da mesma consulta antes de
  compactar; a reconstrução relê todos, e o descarte por versão deixa só o último efeito.
- **Dados pessoais retidos no tópico.** Ver o [DAS do sistema](DAS-sistema-distribuido.md#8-riscos-e-pontos-de-atenção).
- **Chave pública desatualizada.** Se o agendamento trocar o par RSA, o histórico recusa todos os
  tokens até receber a chave nova. A troca precisa ser coordenada.

---

## 8. Governança e referências

- **ADRs que regem este serviço:**
  [ADR-003](../adr/ADR-003-camadas-no-historico.md) (camadas),
  [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) (GraphQL só aqui),
  [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) (verificação pela chave pública),
  [ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md) (modelo de leitura),
  [ADR-010](../adr/ADR-010-consumidores-idempotentes.md) (idempotência),
  [ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) (banco próprio),
  [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (Kafka).
- **C4:** [contêineres](../c4/containers.drawio) e [componentes](../c4/componentes-historico.drawio).
- **Referências:**
  - [Arquitetura em camadas no histórico](../arquitetura/historico-camadas.md): pacotes, fluxos,
    padrões, desvios e regras do build;
  - projeto de referência da Fase 1: [`fase-01/camadas`](../referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/)
    ([GitHub](https://github.com/felipe11dias/postech-restaurantes-app/tree/main/fase-01/camadas/restaurantes));
  - aulas: Fase 3, [GraphQL, Aulas 3](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-03-introducao-ao-graphql.pdf) e
    [4](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-04-construindo-apis-com-graphql.pdf); Fase 3, Mensageria,
    [Aulas 2](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-02-introducao-ao-kafka.pdf) e
    [3](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf); Fase 2,
    [Spring Data, Aula 6 — CAP](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf) — mapa completo em
    [`referencias/`](../referencias/README.md#aulas);
  - [Roadmap](../roadmap.md): schema GraphQL e contrato de eventos;
  - [DAS do sistema](DAS-sistema-distribuido.md).

---

## 9. Histórico

| Data | Versão | Alteração | Autor |
|---|---|---|---|
| 16/12/2026 | 0.1 | Criação do documento: camadas, GraphQL de leitura, consumo pelo Kafka com descarte por versão e reconstrução a partir do tópico compactado. | Felipe Dias Mac Dowell |
| 16/12/2026 | 0.2 | Referências às aulas da Pós-Tech e aos projetos guardados em `docs/referencias`. | Felipe Dias Mac Dowell |
| 18/12/2026 | 1.0 | Versão final para a Sprint 1: resumo para o arquiteto, parâmetros fixados e situação com os esqueletos e as regras ArchUnit da Sprint 0. | Felipe Dias Mac Dowell |
| 19/12/2026 | 1.1 | Situação ao fim da Sprint 1: verificação do token com a chave pública existe; 15 regras ArchUnit. | Felipe Dias Mac Dowell |
