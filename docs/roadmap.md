# Roadmap SDD — Tech Challenge Fase 3 (Sistema Hospitalar)

**Versão 2.0 · concepção de 2026-12-16** · alinhado à [constituição 2.0.0](../.specify/memory/constitution.md);
a conferência da concepção está na [auditoria](auditoria/auditoria-da-concepcao.md).

## Visão geral

Backend hospitalar em **três microsserviços Spring Boot**, cada um com a sua arquitetura, a sua
API (ou nenhuma) e o seu banco, integrados **só por eventos** — Kafka para o histórico, RabbitMQ
para as notificações ([ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)) —, como o enunciado
sugere em "Separação em mais de um serviço":

| Serviço | Responsabilidade | Arquitetura | API | Banco |
| --- | --- | --- | --- | --- |
| `agendamento-service` | Identidade, emissão do token, ciclo de vida da consulta, registro do atendimento | **Arquitetura Limpa** ([ADR-002](adr/ADR-002-arquitetura-limpa-no-agendamento.md)) | **REST** `/api/v1` | PostgreSQL |
| `historico-service` | Histórico de consultas para leitura flexível | **Camadas** ([ADR-003](adr/ADR-003-camadas-no-historico.md)) | **GraphQL**, só queries | PostgreSQL |
| `notificacao-service` | Confirmação imediata e lembrete de 24 h por e-mail | **Camadas** ([ADR-004](adr/ADR-004-camadas-no-notificacoes.md)) | nenhuma | MongoDB |

O desenvolvimento segue **SDD (Spec-Driven Development)**: nenhuma linha de código de produção
antes da spec e do plano que ela implementa (Princípio I da
[constituição](../.specify/memory/constitution.md)).

### O que o desafio pede

| Requisito do enunciado | Como este roadmap atende | Sprint |
| --- | --- | --- |
| Autenticação com Spring Security e acesso por perfil | HTTP Basic troca credenciais por JWT RS256 emitido pelo agendamento; o histórico verifica com a chave pública ([ADR-007](adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)) | 1 |
| Médico vê e edita histórico; enfermeiro registra consultas e acessa histórico; paciente vê só as suas | Matriz de permissões da [F1](../specs/001-autenticacao/spec.md), com a leitura do [ADR-011](adr/ADR-011-interpretacao-das-permissoes.md); cada linha vira teste | 1 a 4 |
| GraphQL para histórico (todos os atendimentos ou só os futuros) | `historicoPaciente` e `minhasConsultas` com `Periodo` TODAS, FUTURAS, PASSADAS, no `historico-service` | 4 |
| Separação em mais de um serviço: agendamento, notificações, histórico (opcional) | Os três, com banco próprio e sem chamada síncrona entre eles ([ADR-001](adr/ADR-001-separacao-em-tres-servicos.md), [ADR-015](adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)) | 1 a 4 |
| Comunicação assíncrona com RabbitMQ ou Kafka | Os dois, cada um pela sua responsabilidade: Kafka (tópico compactado, ordem por consulta) para o histórico e RabbitMQ (fila, retry, DLQ) para as notificações, com caixa de saída por canal e consumidores idempotentes ([ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md), [ADR-009](adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md), [ADR-010](adr/ADR-010-consumidores-idempotentes.md)) | 2 e 3 |
| Documentação, collection Postman, repositório aberto | README, OpenAPI (Swagger UI) no agendamento, GraphiQL no histórico, collection versionada, documento de arquitetura por serviço | 6 |

### SDD em cinco etapas

1. **Constituição** — princípios do projeto inteiro. Versão 2.0.0, que fixa a abordagem da concepção.
2. **Specify** (`spec.md`) — o quê e o porquê, critérios de aceite com código (`CA1`, `CA2`...).
3. **Plan** (`plan.md`) — o como: contratos, **serviço e camada de cada classe**, migrações.
4. **Tasks** (`tasks.md`) — tarefas pequenas, cada uma ligada a um critério.
5. **Implement** — código e testes; todo critério tem teste `F<n>_CA<m>_descricaoCurta`.

Os comandos do Spec Kit usados em cada etapa estão em [`sdd/prompts-spec-kit.md`](sdd/prompts-spec-kit.md).

## Referências

As decisões se apoiam nas aulas da Pós-Tech, nos projetos de referência e em normas, todos
guardados no repositório com índice em [`referencias/`](referencias/README.md). Cada ADR termina
com as aulas (fase, disciplina, aula e página) em que se apoia. Resumo por fonte:

| Fonte | O que dela se aplica | Onde |
| --- | --- | --- |
| Projeto de referência [`postech-fase2-restaurantes-app`](referencias/projetos/postech-fase2-restaurantes-app/) | Pacotes `domain` / `application` / `adapter` / `infrastructure`, portas `I*Gateway`, use cases por ação, `CompositionConfig` sem anotações de framework no núcleo | `agendamento-service` |
| Projeto de referência [`postech-restaurantes-app`](referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/) (`fase-01/camadas`) | `controller` → `service` → `repository`, `entity` e `dto` separados, mapper manual, `@Transactional` só no service | `historico-service` e `notificacao-service` |
| Fase 3 — Arquitetura Distribuída, Aula 1 | Banco por microsserviço (p. 17), circuit breaker (p. 19) | ADR-001, ADR-015, Sprint 5 |
| Fase 3 — Resiliência, Aulas 2 e 3 | Retry, circuit breaker e fallback com Resilience4j | Sprint 5 |
| Fase 3 — Monitoramento, Aula 4 | Actuator, Prometheus, Grafana | Sprint 5 |
| Fase 3 — Mensageria, Aulas 1, 4 e 5 | Topic exchange (Aula 5, p. 8), ack e rejeição (p. 8), DLQ (p. 9) | ADR-006, ADR-010, Sprint 3 |
| Fase 3 — Mensageria, Aulas 2 e 3 | Kafka: *consumer groups* (Aula 2, p. 8), ordem por partição (Aula 3, p. 5), retomada pelo offset (p. 6), KRaft (p. 6–7) | ADR-006, Sprint 4 |
| Fase 3 — GraphQL, Aulas 3 e 4 | Queries, resolvers leves com a regra no service, DataLoader contra N+1 (Aula 4, p. 5–6) | ADR-003, ADR-005, Sprint 4 |
| Fase 3 — Segurança, Aulas 1 a 5 | `UserDetailsService` e BCrypt (1); JWT, OAuth2 e chaves com OpenSSL (2); criptografia assimétrica (3); API gateway (4); testes de segurança e OWASP ZAP (5) | ADR-007, Sprints 1, 5 e 6 |

Das Fases 1 e 2 vêm a base que os três serviços compartilham: Docker e Compose (Fase 1, Containers,
Aulas 1, 3 e 5), REST e OpenAPI (Fase 1, Spring MVC, Aulas 3 a 5), SOLID e padrões de projeto (Fase 1),
modelagem relacional e de documentos (Fase 2, Modelagem, Aulas 2 e 4), Spring Data com JPA e MongoDB
(Fase 2, Spring Data, Aulas 1, 3 e 4), testes com Mockito e de integração (Fase 2, Testes, Aulas 3 e
4) e a Arquitetura Limpa (Fase 2, Clean Architecture, Aulas 1 a 7). O mapa aula por aula está em
[`referencias/`](referencias/README.md#aulas).

## Arquitetura

```mermaid
flowchart LR
  cliente([Cliente / Postman])
  subgraph AG[agendamento-service · Arquitetura Limpa]
    rest[REST /api/v1] --> uc[use cases] --> gw[gateways]
  end
  subgraph HI[historico-service · camadas]
    gql[GraphQL] --> hs[service] --> hr[repository]
    hl[listener] --> hs
  end
  subgraph NO[notificacao-service · camadas]
    nl[listener] --> ns[service] --> nr[repository]
    sch[agendador 1 min] --> ns
  end
  pgA[(PostgreSQL agendamento)]
  pgH[(PostgreSQL historico)]
  mg[(MongoDB notificacao)]
  kf{{Kafka hospital.consultas.eventos}}
  mq{{RabbitMQ hospital.consultas}}
  mail[[Mailpit]]

  cliente -- Basic → JWT, comandos --> rest
  cliente -- JWT, queries --> gql
  gw --> pgA
  gw -- caixa de saída · canal KAFKA --> kf
  gw -- caixa de saída · canal RABBITMQ --> mq
  kf -- grupo historico-service --> hl
  mq -- notificacao.consultas --> nl
  hr --> pgH
  nr --> mg
  ns --> mail
```

Nenhuma seta liga um serviço ao banco de outro, nem um serviço a outro diretamente: os únicos
canais são os brokers. A visão completa do sistema está no [DAS](DAS/DAS-sistema-distribuido.md). A arquitetura interna de cada um está em [`arquitetura/`](arquitetura/README.md).

### Fluxo de ponta a ponta: agendar uma consulta

1. O enfermeiro obtém o token: `POST /api/v1/auth/token` com HTTP Basic.
2. Envia `POST /api/v1/consultas` com o token. O `ConsultaRestController` (infraestrutura)
   verifica o perfil com `@PreAuthorize` e chama o `ConsultaController` (adapter).
3. O `AgendarConsultaUseCase` aplica RN1 e RN2 pelas portas e, dentro do `IUnitOfWork`, grava a
   consulta, o anúncio em `evento_publicado` e uma entrega pendente por canal em
   `evento_entrega` — uma transação só.
4. Confirmada a transação, o adapter pede a publicação dos pendentes; o que falhar fica para a
   varredura do seu canal ([ADR-009](adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md)).
   A resposta é `201` com `Location` e `ETag: "1"`.
5. O anúncio vai ao tópico Kafka `hospital.consultas.eventos`, com a consulta como chave, e à
   exchange RabbitMQ `hospital.consultas`, que o roteia para `notificacao.consultas`.
6. O `notificacao-service` grava a confirmação e o lembrete no MongoDB e envia o e-mail ao
   Mailpit; o `historico-service` faz o upsert em `consulta_historico`. Os dois ignoram um
   `eventId` repetido.

### Estrutura do repositório (alvo)

```text
hospital-tech-challenge/
├── pom.xml                       # pai multi-módulo com os três serviços
├── Dockerfile                    # build único, um target por serviço (Sprint 1)
├── docker-compose.yml            # infraestrutura agora; serviços a partir da Sprint 1
├── agendamento-service/          # br.com.fiap.hospital.agendamento
│   └── domain/ application/ adapter/ infrastructure/
├── historico-service/            # br.com.fiap.hospital.historico
│   └── controller/ service/ repository/ entity/ dto/ mapper/ messaging/ security/ exception/ config/
├── notificacao-service/          # br.com.fiap.hospital.notificacao
│   └── messaging/ scheduler/ service/ repository/ document/ mail/ dto/ migration/ config/
├── specs/00N-*/                  # spec.md, checklists/, plan.md, tasks.md
├── docs/
│   ├── roadmap.md                # este arquivo
│   ├── adr/                      # ADR-001 a ADR-015
│   ├── DAS/                      # documento de arquitetura: sistema e cada serviço
│   ├── c4/                       # diagramas C4 (draw.io)
│   ├── arquitetura/              # um documento por serviço
│   ├── db/                       # modelo de dados por serviço (.dbml + SVG)
│   ├── auditoria/                # auditoria da concepção
│   ├── referencias/              # aulas, projetos de referência e normas
│   ├── sprints/                  # relatório de cada sprint
│   └── sdd/                      # prompts do Spec Kit
└── postman/                      # collection e ambiente (Sprint 6)
```

## Decisões

Quinze registros em [`docs/adr/`](adr/README.md). Os cinco primeiros fixam a forma do sistema
(separação, arquitetura de cada serviço, estilo de API); os demais, a mensageria, a segurança, os
dados e a stack. Cada um termina com as aulas e os projetos em que se apoia.

## Especificações

Seis funcionalidades em [`specs/`](../specs/constitution.md), com a matriz de permissões na
[F1](../specs/001-autenticacao/spec.md#matriz-de-permissões).

| Código | Funcionalidade | Serviço | Sprint |
| --- | --- | --- | --- |
| F1 | Autenticação e perfis de acesso | agendamento (emissor) e histórico (verificador) | 1 |
| F2 | Agendar consulta | agendamento | 2 |
| F3 | Modificar consulta e registrar atendimento | agendamento | 2 |
| F4 | Notificar o paciente | notificações | 3 |
| F5 | Histórico do paciente via GraphQL | histórico | 4 |
| F6 | Operabilidade e entrega | todos | 5 e 6 |

### Requisitos não funcionais

| Código | Requisito | Como verificar |
| --- | --- | --- |
| RNF1 | Senhas só em BCrypt; chave privada fora do repositório | Teste de hash e `gitleaks` no CI |
| RNF2 | Tudo sobe com `docker compose up --build` em máquina limpa | Ensaio antes da entrega |
| RNF3 | Mensagens, filas e tópico duráveis; nada se perde se um broker reiniciar | Reiniciar cada broker com mensagens pendentes |
| RNF4 | `/actuator/health` e `/actuator/prometheus` em cada serviço | Collection |
| RNF5 | Erros REST em `ProblemDetail`; erros GraphQL com `BAD_REQUEST`, `FORBIDDEN`, `NOT_FOUND`; nunca stack trace | Testes de integração |
| RNF6 | Nenhum alerta alto no OWASP ZAP baseline | Relatório no repositório |
| RNF7 | A arquitetura de cada serviço é verificada no build | 54 regras ArchUnit em `mvn verify` (28 + 14 + 12) |
| RNF8 | O banco do histórico é reconstruível pelo tópico compactado | Apagar o banco, voltar o offset e comparar |

### Parâmetros técnicos

Fixados na revisão final da Sprint 0; o detalhe de cada um está no DAS do serviço. SLA, RTO, RPO e
volume continuam a definir com stakeholders.

| Onde | Parâmetro | Valor | Detalhe |
| --- | --- | --- | --- |
| Caixa de saída (agendamento) | Varredura de cada canal | a cada 5 s, lote de até 100, em ordem de `ocorrido_em` | [DAS do agendamento](DAS/DAS-agendamento.md#63-parâmetros-fixados) |
| Caixa de saída (agendamento) | Tentativas por entrega | sem limite; alerta a partir da 10.ª | idem |
| Caixa de saída (agendamento) | Retenção das entregas publicadas | 7 dias, expurgo diário (Sprint 5) | idem |
| Listener Kafka (histórico) | Tentativas antes do `.DLT` | 3, com espera de 1 s, 2 s e 4 s | [DAS do histórico](DAS/DAS-historico.md#63-parâmetros-fixados) |
| Listener RabbitMQ (notificações) | Tentativas antes da DLQ | 3, com espera de 1 s, 2 s e 4 s | [DAS das notificações](DAS/DAS-notificacoes.md#63-parâmetros-fixados) |
| Envio de e-mail (notificações) | Timeout, retry e circuit breaker | 5 s; até 2 repetições com 2 s; abre com 50 % de falha em 10 chamadas, 30 s aberto | idem |
| Envio de e-mail (notificações) | Tentativas por notificação | 3 ciclos do agendador (1 por minuto), depois `FALHA` | idem |

## Contratos

### Token

Emitido pelo agendamento, assinado com RS256, validade de 1 hora
([ADR-007](adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)):

| Claim | Conteúdo |
| --- | --- |
| `sub` | login |
| `uid` | identificação do usuário — a autoria por referência |
| `roles` | `["MEDICO"]`, `["ENFERMEIRO"]` ou `["PACIENTE"]`, sem prefixo |
| `pacienteId` | só para PACIENTE |
| `iss` | `agendamento-service` |
| `exp` | emissão + 1 h |

### REST do agendamento

| Método e rota | Operação | Perfis | Sucesso | Spec |
| --- | --- | --- | --- | --- |
| `POST /api/v1/auth/token` (Basic) | obter token | todos | 200 | F1 |
| `POST /api/v1/consultas` | agendar | MEDICO, ENFERMEIRO | 201 + `Location` + `ETag` | F2 |
| `GET /api/v1/consultas/{id}` | ler uma consulta | MEDICO, ENFERMEIRO | 200 + `ETag` | F2 |
| `PATCH /api/v1/consultas/{id}` | remarcar e/ou trocar o médico | MEDICO, ENFERMEIRO | 200 + `ETag` | F3 |
| `POST /api/v1/consultas/{id}/cancelamento` | cancelar | MEDICO, ENFERMEIRO | 200 + `ETag` | F3 |
| `POST /api/v1/consultas/{id}/atendimento` | registrar atendimento | MEDICO | 200 + `ETag` | F3 |

As três operações sobre consulta existente exigem `If-Match: "<versao>"`.

| Situação | Status | Spec |
| --- | --- | --- |
| Validação (data não futura, motivo longo, corpo vazio) | 400 | F2 FR-004, FR-007 |
| Sem token, token inválido ou expirado | 401 | F1 FR-007 |
| Perfil sem permissão | 403 | F1 FR-008 |
| Paciente, médico ou consulta inexistente | 404 | F2 FR-006, F3 FR-012 |
| Conflito de agenda | 409 | F2 FR-005 |
| `If-Match` com versão desatualizada | 412 | F3 FR-009 |
| Transição de status proibida | 422 | F3 FR-006 |
| `If-Match` ausente | 428 | F3 FR-015 |

Corpo de erro em `ProblemDetail` (RFC 9457):

```json
{
  "type": "https://hospital.example/problemas/conflito-de-agenda",
  "title": "Conflito de agenda",
  "status": 409,
  "detail": "O médico já tem consulta em 2026-12-20T14:30:00-03:00",
  "instance": "/api/v1/consultas"
}
```

Exemplo de agendamento:

```http
POST /api/v1/consultas
Authorization: Bearer <token>
Content-Type: application/json

{ "pacienteId": "3a7e…", "medicoId": "c42b…", "dataHora": "2026-12-20T14:30:00-03:00", "motivo": "Retorno" }
```

```http
HTTP/1.1 201 Created
Location: /api/v1/consultas/9f1c…
ETag: "1"
```

### GraphQL do histórico

```graphql
type Query {
  historicoPaciente(pacienteId: ID!, periodo: Periodo = TODAS,
                    pagina: Int = 0, tamanho: Int = 20): PaginaHistorico!
  minhasConsultas(periodo: Periodo = FUTURAS): [ConsultaHistorico!]!
}

enum Periodo { TODAS FUTURAS PASSADAS }

type PaginaHistorico {
  itens: [ConsultaHistorico!]!
  total: Int!
  pagina: Int!
  temProxima: Boolean!
}

type ConsultaHistorico {
  consultaId: ID!
  dataHora: DateTime!
  status: String!
  medico: MedicoHistorico!     # resolvido em lote (@BatchMapping) — F5 FR-014
  motivo: String
  observacoes: String          # chega pelo anúncio consulta.realizada
  motivoCancelamento: String   # chega pelo anúncio consulta.cancelada
  registradoPorNome: String!
}

type MedicoHistorico {
  medicoId: ID!
  nome: String!
  especialidade: String
}

scalar DateTime
```

Sem `type Mutation`: o histórico só é escrito pelos anúncios (F5 FR-016).

### Eventos

O mesmo anúncio sai por dois canais ([ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)):

| Item | Kafka — histórico | RabbitMQ — notificações |
| --- | --- | --- |
| Destino | tópico `hospital.consultas.eventos` (3 partições, `cleanup.policy=compact`) | exchange `hospital.consultas` (topic, durável) |
| Chave / roteamento | chave `consultaId` | routing keys `consulta.agendada`, `consulta.reagendada`, `consulta.cancelada`, `consulta.realizada` |
| Consumidor | grupo `historico-service` | fila `notificacao.consultas`, binding `consulta.*` |
| Mensagens mortas | `hospital.consultas.eventos.DLT` | `notificacao.consultas.dlq`, via `hospital.consultas.dlx` (direct) |
| Cabeçalhos | `eventId`, `tipo` | `eventId`, `tipo`, `contentType=application/json` |
| Formato | JSON | JSON, mensagem persistente |

```json
{
  "eventId": "5b0d6f3e-8a51-4f7b-9f0e-2a1c7d9e4b10",
  "tipo": "CONSULTA_AGENDADA",
  "ocorridoEm": "2026-12-16T18:00:00Z",
  "consultaId": "9f1c…",
  "versao": 1,
  "pacienteId": "3a7e…",
  "pacienteNome": "Maria Souza",
  "pacienteEmail": "maria@exemplo.com",
  "medicoId": "c42b…",
  "medicoNome": "Dr. Gregory House",
  "medicoEspecialidade": "Clínica médica",
  "dataHora": "2026-12-20T14:30:00-03:00",
  "status": "AGENDADA",
  "motivo": "Retorno",
  "observacoes": null,
  "motivoCancelamento": null,
  "registradoPor": { "usuarioId": "7d10…", "nome": "Enf. Ana Lima", "perfil": "ENFERMEIRO" }
}
```

O anúncio carrega tudo o que os consumidores exibem (*event-carried state transfer*), porque
nenhum deles pode chamar o agendamento. `versao` deixa o histórico descartar anúncio fora de
ordem; `eventId` deixa os dois consumidores descartarem entrega repetida. A correspondência
campo a campo com as colunas e documentos está em [`db/`](db/README.md).

## Roadmap por sprints

Os sprints 1 a 3 são o caminho crítico (segurança, agendamento, mensageria) e cobrem os
requisitos obrigatórios. Cada sprint começa pelo `plan.md` e termina numa definição de pronto
verificável.

### Sprint 0 — Concepção (concluído em 2026-12-16)

Objetivo: a abordagem do projeto decidida e documentada antes de qualquer código de funcionalidade.

- [x] Reunir as referências no repositório: e-books das Fases 1 a 3, projetos de referência e normas ([`referencias/`](referencias/README.md))
- [x] Escrever a constituição 2.0.0: arquitetura por serviço verificada em build, um banco por serviço, Kafka no histórico e RabbitMQ nas notificações
- [x] Registrar ADR-001 a ADR-015, cada um com alternativas e referências
- [x] Escrever F1 a F6 com códigos de critério, o serviço de cada funcionalidade e as aulas de apoio
- [x] Modelar os dados por serviço em `docs/db` (DBML e imagens), com a caixa de saída por canal
- [x] Escrever este roadmap, os documentos de arquitetura, os DAS, os diagramas C4 e a auditoria da concepção
- [x] Subir a infraestrutura local (`docker-compose.yml`), o `pom.xml` pai e o CI
- [x] Criar os três módulos na arquitetura de cada um, com todas as dependências da stack e os pacotes documentados (`package-info`)
- [x] Modelar a arquitetura em ArchUnit: 28 regras no agendamento, 14 no histórico, 12 nas notificações
- [x] Fixar os parâmetros técnicos da caixa de saída, dos listeners e do envio de e-mail ([parâmetros](#parâmetros-técnicos))
- [x] Finalizar os DAS (versão 1.0) com o resumo para o arquiteto

Pronto quando: `docker compose up` sobe a infraestrutura, `mvn verify` passa nos três módulos com
as regras ArchUnit, uma violação proposital quebra o build e todo link interno resolve.

### Sprint 1 — Segurança (F1)

Objetivo: ninguém entra sem token, e os três serviços sobem no compose.

- [ ] `plan.md` e `tasks.md` de F1, dizendo serviço e camada de cada classe
- [ ] `Dockerfile` com um alvo por serviço; serviços no compose (portas 8081, 8082, 8083)
- [ ] Teste de contexto de cada serviço com Testcontainers (sobe com banco e brokers)
- [ ] Agendamento — domínio `Usuario`, `Perfil` e pessoas; porta `ICredencialReader`; `CarregarCredencialUseCase` e `EmitirTokenUseCase`
- [ ] Agendamento — `V1__identidade_e_cadastros.sql` com perfis, cadastros e usuários de demonstração em BCrypt
- [ ] Agendamento — `UserDetailsService` na infraestrutura chamando o adapter; duas cadeias de filtros (Basic só no `/auth/token`, JWT no resto)
- [ ] Agendamento — `JwtTokenEncoder` (Nimbus) atrás de `ITokenEncoder`; chaves RSA geradas com OpenSSL e montadas por volume
- [ ] Histórico — resource server com a chave pública, sem tabela de usuários (F1 FR-011)
- [ ] Testes F1 CA1–CA14 nos dois serviços

Pronto quando: todos os critérios de F1 passam, os três serviços sobem no compose e as regras ArchUnit continuam verdes.

### Sprint 2 — Agendamento REST (F2, F3)

Objetivo: médicos e enfermeiros criam e alteram consultas pela API REST, com as regras no domínio.

- [ ] `plan.md` e `tasks.md` de F2 e F3
- [ ] Domínio `Consulta` com transições (FR-013 da F3) e `Atendimento`; exceções de domínio
- [ ] Use cases `AgendarConsulta`, `BuscarConsulta`, `RemarcarConsulta`, `CancelarConsulta`, `RegistrarAtendimento`
- [ ] `V2__consulta_e_atendimento.sql` com índice único parcial da RN2; `V3__evento_publicado.sql`
- [ ] Caixa de saída: anúncio e entregas por canal na mesma unidade; publicação após o commit; uma varredura por canal
- [ ] Publicadores `AnuncioPublisherRabbit` e `AnuncioPublisherKafka` (infraestrutura)
- [ ] `ConsultaRestController` com `@PreAuthorize`, `ETag`/`If-Match`, `ProblemDetail` e springdoc
- [ ] Testes de unidade do domínio e dos use cases sem Spring; MockMvc por perfil; Testcontainers para a persistência

Pronto quando: F2 e F3 passam, a matriz de permissões do agendamento está coberta e o Swagger UI
mostra as seis operações.

### Sprint 3 — Mensageria e notificações (F4)

Objetivo: agendar ou alterar uma consulta gera e-mail no Mailpit, sem acoplar os serviços.

- [ ] `plan.md` e `tasks.md` de F4
- [ ] Topologia como `@Bean`: exchange, filas, bindings, DLX e DLQ
- [ ] `ConsultaAnuncioListener` (messaging) → `NotificacaoService` → `NotificacaoRepository` (MongoDB)
- [ ] Changelogs Mongock: validadores `$jsonSchema`, índice único parcial do lembrete, TTL de `evento_processado`
- [ ] `LembreteScheduler` a cada minuto, reservando por `findOneAndUpdate` (PENDENTE → ENVIANDO)
- [ ] Retry do listener (3 tentativas, backoff) e rejeição sem reenfileirar
- [ ] Testes com Testcontainers (RabbitMQ + MongoDB) e Awaitility

Pronto quando: "agendar, ver o e-mail, parar o serviço, agendar de novo, religar e ver o segundo
e-mail" funciona.

### Sprint 4 — Histórico GraphQL (F5)

Objetivo: consultas flexíveis sobre o histórico, inclusive "só as futuras".

- [ ] `plan.md` e `tasks.md` de F5
- [ ] `V1__historico_de_consultas.sql`; entidades `ConsultaHistorico`, `PacienteHistorico`, `MedicoHistorico`
- [ ] Tópico compactado e DLT declarados como `@Bean` (`NewTopic`)
- [ ] `ConsultaAnuncioListener` (`@KafkaListener`, grupo `historico-service`) → `AtualizacaoHistoricoService`: upsert por consulta, descartando versão menor ou igual; offset confirmado após o commit
- [ ] Teste de reconstrução: apagar o banco, voltar o offset, comparar (F5 CA17)
- [ ] `HistoricoGraphQlController` com `@QueryMapping` e `@BatchMapping`, sem regra de negócio
- [ ] `HistoricoService` com a regra do PACIENTE (identificação lida do token)
- [ ] `DataFetcherExceptionResolverAdapter` para `BAD_REQUEST`, `FORBIDDEN`, `NOT_FOUND`
- [ ] Testes com `HttpGraphQlTester`, incluindo o que conta consultas ao banco

Pronto quando: F5 passa, a consulta "só futuras" responde no GraphiQL e o histórico se
reconstrói a partir do tópico.

### Sprint 5 — Resiliência e observabilidade (F6, parte 1)

Objetivo: o sistema degrada com controle e dá para ver o que acontece.

- [ ] Circuit breaker e retry no envio de e-mail (Resilience4j), com fallback que mantém PENDENTE
- [ ] Actuator `health`, `info`, `prometheus` nos três, com saúde do banco e do broker de cada serviço
- [ ] Logs com `consultaId` e `eventId` no MDC
- [ ] Opcional: Prometheus e Grafana no compose; gateway na frente dos serviços

Pronto quando: derrubar o Mailpit não derruba as notificações, e os lembretes saem quando ele volta.

### Sprint 6 — Qualidade e entrega (F6, parte 2)

Objetivo: um professor clona, sobe e valida cada requisito em menos de 15 minutos.

- [ ] Collection Postman: pastas por perfil (REST e GraphQL) e cenários negativos, inclusive 412
- [ ] README completo (roteiro abaixo)
- [ ] OWASP ZAP baseline contra o agendamento; relatório no repositório
- [ ] Revisão contra o checklist de entrega; tag `v1.0.0`

Pronto quando: um clone novo em outra máquina roda de ponta a ponta só com o README.

## Testes e entregáveis

Cada critério de aceite tem ao menos um teste com o código no nome, por exemplo
`F3_CA6_enfermeiroNaoRegistraAtendimento`.

| Tipo | Ferramenta | Serviço | O que cobre |
| --- | --- | --- | --- |
| Arquitetura | ArchUnit | os três | Regra de dependência (limpa), camadas (histórico e notificações) |
| Unidade | JUnit 5, Mockito, AssertJ | agendamento | Entidades, objetos de valor e use cases, sem Spring |
| Unidade | JUnit 5, Mockito | histórico, notificações | Services, mappers, cálculo do `enviarEm` |
| API REST e segurança | MockMvc, spring-security-test | agendamento | Matriz de permissões, códigos HTTP, `ETag`/`If-Match` |
| GraphQL | `HttpGraphQlTester` | histórico | Queries, períodos, regra do paciente, códigos de erro, N+1 |
| Persistência | Testcontainers PostgreSQL e MongoDB | os três | Migrações, índices, `@Version`, upsert |
| Mensageria | Testcontainers Kafka e RabbitMQ, Awaitility | os três | Publicação por canal após o commit, ordem por consulta, consumo, duplicado, DLQ e DLT |
| Segurança dinâmica | OWASP ZAP baseline | agendamento | Cabeçalhos, exposição de erro |

Exemplo:

```java
@Test
void F3_CA6_enfermeiroNaoRegistraAtendimento() throws Exception {
    mvc.perform(post("/api/v1/consultas/{id}/atendimento", consultaId)
            .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ENFERMEIRO")))
            .header("If-Match", "\"1\"")
            .contentType(APPLICATION_JSON)
            .content("""
                { "observacoes": "ok" }
                """))
       .andExpect(status().isForbidden());
}
```

### Collection Postman

- Ambiente com `baseAgendamento`, `baseHistorico`, `token`, `consultaId`, `etag`.
- "0. Autenticação": um `POST /api/v1/auth/token` por perfil, salvando o token.
- "1. Médico", "2. Enfermeiro", "3. Paciente": REST no agendamento, GraphQL no histórico.
- "4. Cenários negativos": sem token, token adulterado, paciente lendo histórico alheio, `If-Match`
  desatualizado (412) e ausente (428).
- Exportada em `postman/hospital.postman_collection.json` e `postman/local.postman_environment.json`.

### Roteiro do README

1. O que é o sistema e quais requisitos atende.
2. Arquitetura dos três serviços e fluxo de eventos.
3. Como rodar: chaves, `docker compose up --build`, portas.
4. Usuários de demonstração.
5. Endpoints: REST e Swagger UI; GraphQL e GraphiQL, com exemplos.
6. Mensageria: tópico e DLT do Kafka (interface em 8090), exchange, fila e DLQ do RabbitMQ (15672), Mailpit (8025).
7. Decisões e interpretação das permissões.
8. Testes, regras de arquitetura e relatório do ZAP.

### Checklist de entrega por critério de avaliação

**Funcionalidade**

- [ ] Os três perfis autenticam e recebem token
- [ ] Cada linha da matriz de permissões se comporta como especificado
- [ ] GraphQL lista todos os atendimentos e só os futuros
- [ ] Criar ou alterar consulta gera mensagem no RabbitMQ e e-mail no Mailpit, e o histórico reflete pelo Kafka
- [ ] Lembrete automático 24 horas antes

**Qualidade do código**

- [ ] Agendamento em Arquitetura Limpa, histórico e notificações em camadas — e o ArchUnit prova
- [ ] Injeção por construtor, DTOs como `record`, entidades fora da API
- [ ] Nenhum segredo no repositório; `mvn verify` verde

**Documentação**

- [ ] README cobre os 8 tópicos
- [ ] Specs, ADRs, arquitetura por serviço e modelo de dados no repositório

**Collections e repositório**

- [ ] Collection e ambiente exportados e testados do zero
- [ ] Repositório público, um commit por tarefa, clone limpo roda só com o README
