# Roadmap SDD — Tech Challenge Fase 3 (Sistema Hospitalar)

**Versão 2.3 · revisada em 2026-12-19**, ao fim da Sprint 1 ([relatório](sprints/sprint-1-relatorio.md)),
sobre os [DAS](DAS/DAS-sistema-distribuido.md) e os [ADR-001 a ADR-018](#decisões) · alinhado à
[constituição 3.0.0](../.specify/memory/constitution.md); a conferência da concepção está na
[auditoria](auditoria/auditoria-da-concepcao.md).

Em caso de divergência, valem os ADRs e os DAS: este roadmap os resume e diz em que sprint cada
decisão vira código. Os riscos que ainda pedem decisão estão em [Riscos e pendências](#riscos-e-pendências).

## Visão geral

Backend hospitalar em **três microsserviços Spring Boot**, cada um com a sua arquitetura, a sua
API (ou nenhuma) e o seu banco, integrados **só por eventos** — Kafka para o histórico, RabbitMQ
para as notificações ([ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)) —, como o enunciado
sugere em "Separação em mais de um serviço":

| Serviço | Responsabilidade | Arquitetura | API | Banco |
| --- | --- | --- | --- | --- |
| `scheduling-service` | Identidade, emissão do token, ciclo de vida da consulta, registro do atendimento | **Arquitetura Limpa** ([ADR-002](adr/ADR-002-arquitetura-limpa-no-agendamento.md)) | **REST** `/api/v1` | PostgreSQL |
| `history-service` | Histórico de consultas para leitura flexível | **Camadas** ([ADR-003](adr/ADR-003-camadas-no-historico.md)) | **GraphQL**, só queries | PostgreSQL |
| `notification-service` | Avisos de confirmação, alteração e cancelamento, e lembrete de 24 h, por e-mail ([ADR-014](adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md)) | **Camadas** ([ADR-004](adr/ADR-004-camadas-no-notificacoes.md)) | nenhuma | MongoDB |

O desenvolvimento segue **SDD (Spec-Driven Development)**: nenhuma linha de código de produção
antes da spec e do plano que ela implementa (Princípio I da
[constituição](../.specify/memory/constitution.md)).

### O que o desafio pede

| Requisito do enunciado | Como este roadmap atende | Sprint |
| --- | --- | --- |
| Autenticação com Spring Security e acesso por perfil | HTTP Basic troca credenciais por JWT RS256 emitido pelo agendamento; o histórico verifica com a chave pública ([ADR-007](adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)) | 1 |
| Médico vê e edita histórico; enfermeiro registra consultas e acessa histórico; paciente vê só as suas | Matriz de permissões da [F1](../specs/001-autenticacao/spec.md), com a leitura do [ADR-011](adr/ADR-011-interpretacao-das-permissoes.md); cada linha vira teste | 1 a 4 |
| GraphQL para histórico (todos os atendimentos ou só os futuros) | `patientHistory` e `myAppointments` com `Period` ALL, UPCOMING, PAST, no `history-service` | 4 |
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
com índice em [`referencias/`](referencias/README.md) (os e-books das aulas ficam só na cópia local,
fora do Git). Cada ADR termina
com as aulas (fase, disciplina, aula e página) em que se apoia. Resumo por fonte:

| Fonte | O que dela se aplica | Onde |
| --- | --- | --- |
| Projeto de referência [`postech-fase2-restaurantes-app`](referencias/projetos/postech-fase2-restaurantes-app/) | Pacotes `domain` / `application` / `adapter` / `infrastructure`, portas `I*Gateway`, use cases por ação, `CompositionConfig` sem anotações de framework no núcleo | `scheduling-service` |
| Projeto de referência [`postech-restaurantes-app`](referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/) (`fase-01/camadas`) | `controller` → `service` → `repository`, `entity` e `dto` separados, mapper manual, `@Transactional` só no service | `history-service` e `notification-service` |
| Fase 3 — Arquitetura Distribuída, Aula 1 | Banco por microsserviço (p. 17), circuit breaker (p. 19) | ADR-001, ADR-015, Sprint 3 |
| Fase 3 — Resiliência, Aulas 2 e 3 | Retry, circuit breaker e fallback com Resilience4j | Sprint 3 (envio de e-mail) e Sprint 5 (métricas do circuito) |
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
  subgraph AG[scheduling-service · Arquitetura Limpa]
    rest[REST /api/v1] --> uc[use cases] --> gw[gateways]
  end
  subgraph HI[history-service · camadas]
    gql[GraphQL] --> hs[service] --> hr[repository]
    hl[listener] --> hs
  end
  subgraph NO[notification-service · camadas]
    nl[listener] --> ns[service] --> nr[repository]
    sch[agendador 1 min] --> ns
  end
  pgA[(PostgreSQL agendamento)]
  pgH[(PostgreSQL historico)]
  mg[(MongoDB notificacao)]
  kf{{Kafka hospital.appointments.events}}
  mq{{RabbitMQ hospital.appointments}}
  mail[[Mailpit]]

  cliente -- Basic → JWT, comandos --> rest
  cliente -- JWT, queries --> gql
  gw --> pgA
  gw -- caixa de saída · canal KAFKA --> kf
  gw -- caixa de saída · canal RABBITMQ --> mq
  kf -- grupo history-service --> hl
  mq -- notification.appointments --> nl
  hr --> pgH
  nr --> mg
  ns --> mail
```

Nenhuma seta liga um serviço ao banco de outro, nem um serviço a outro diretamente: os únicos
canais são os brokers. A visão completa do sistema está no [DAS](DAS/DAS-sistema-distribuido.md). A arquitetura interna de cada um está em [`arquitetura/`](arquitetura/README.md).

### Fluxo de ponta a ponta: agendar uma consulta

1. O enfermeiro obtém o token: `POST /api/v1/auth/token` com HTTP Basic.
2. Envia `POST /api/v1/appointments` com o token. O `AppointmentRestController` (infraestrutura)
   verifica o perfil com `@PreAuthorize` e chama o `AppointmentController` (adapter).
3. O `ScheduleAppointmentUseCase` aplica RN1 e RN2 pelas portas e, dentro do `IUnitOfWork`, grava a
   consulta, o anúncio em `published_event` e uma entrega pendente por canal em
   `event_delivery` — uma transação só.
4. Confirmada a transação, o adapter pede a publicação dos pendentes; o que falhar fica para a
   varredura do seu canal ([ADR-009](adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md)).
   A resposta é `201` com `Location` e `ETag: "1"`.
5. O anúncio vai ao tópico Kafka `hospital.appointments.events`, com a consulta como chave, e à
   exchange RabbitMQ `hospital.appointments`, que o roteia para `notification.appointments`.
6. O `notification-service` grava a confirmação e o lembrete no MongoDB e envia o e-mail ao
   Mailpit; o `history-service` faz o upsert em `appointment_history`. Os dois ignoram um
   `eventId` repetido.

### Estrutura do repositório

```text
hospital-tech-challenge/
├── pom.xml                       # pai multi-módulo com os três serviços
├── Dockerfile                    # um alvo por serviço (agendamento, historico, notificacao)
├── docker-compose.yml            # infraestrutura e os três serviços, no perfil local
├── scheduling-service/          # br.com.fiap.hospital.scheduling (pacotes e ArchUnit desde a Sprint 0)
│   └── domain/ application/ adapter/ infrastructure/
├── history-service/            # br.com.fiap.hospital.history
│   └── controller/ service/ repository/ entity/ dto/ mapper/ messaging/ security/ exception/ config/
├── notification-service/          # br.com.fiap.hospital.notification
│   └── messaging/ scheduler/ service/ repository/ document/ mail/ dto/ migration/ config/
├── specs/00N-*/                  # spec.md, checklists/, plan.md, tasks.md
├── docs/
│   ├── roadmap.md                # este arquivo
│   ├── adr/                      # ADR-001 a ADR-018
│   ├── DAS/                      # documento de arquitetura: sistema e cada serviço
│   ├── c4/                       # diagramas C4 (draw.io)
│   ├── arquitetura/              # um documento por serviço
│   ├── db/                       # modelo de dados por serviço (.dbml + SVG)
│   ├── auditoria/                # auditoria da concepção
│   ├── referencias/              # aulas, projetos de referência e normas
│   ├── sprints/                  # relatório de cada sprint
│   └── sdd/                      # prompts do Spec Kit
└── postman/                      # collection, ambiente, prints e ferramentas (a cada sprint, ADR-017)
```

## Decisões

Dezessete registros em [`docs/adr/`](adr/README.md), todos **aceitos**. Os cinco primeiros fixam a
forma do sistema; do 6 ao 15, a mensageria, a segurança, os dados e a stack; o 16 e o 17, o que
toda sprint entrega além do código. Um ADR aceito não é
editado: mudar uma decisão exige um ADR novo que substitua o anterior. A última coluna diz em que
sprint a decisão vira código.

| ADR | Tema | Decisão | Sprint |
| --- | --- | --- | --- |
| [ADR-001](adr/ADR-001-separacao-em-tres-servicos.md) | Três serviços, com as responsabilidades que o enunciado separa | Cada responsabilidade do enunciado é um serviço com o seu banco: agendamento escreve, notificações avisa, histórico responde; eles só se falam por eventos. | 0 (módulos e bancos), 1 a 4 |
| [ADR-002](adr/ADR-002-arquitetura-limpa-no-agendamento.md) | Arquitetura Limpa no serviço de agendamento | O agendamento, que concentra as regras de negócio, usa Arquitetura Limpa em quatro anéis, com o Spring só na infraestrutura; 28 regras ArchUnit provam isso em build. | 0 (28 regras ArchUnit), 1 e 2 |
| [ADR-003](adr/ADR-003-camadas-no-historico.md) | Arquitetura em camadas, com GraphQL, no serviço de histórico | O histórico, que só lê, usa camadas `controller` → `service` → `repository`, sem as portas da Arquitetura Limpa; 14 regras ArchUnit provam isso em build. | 0 (14 regras), 4 |
| [ADR-004](adr/ADR-004-camadas-no-notificacoes.md) | Camadas, sem API de negócio, no serviço de notificações | O serviço de notificações usa camadas, sem API de negócio: o listener e o agendador delegam ao service; 12 regras ArchUnit provam isso em build. | 0 (12 regras), 3 |
| [ADR-005](adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) | REST no agendamento, GraphQL somente no histórico | Comandos de escrita no agendamento por REST, com `ETag`/`If-Match`; consultas flexíveis só no histórico, por GraphQL de leitura; gRPC não é usado. | 2 (REST) e 4 (GraphQL) |
| [ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | Kafka para o histórico, RabbitMQ para as notificações | O histórico recebe os anúncios pelo Kafka (ordem por consulta, tópico compactado, reconstrução); as notificações, pelo RabbitMQ (ack, retry e DLQ por mensagem). | 2 (publicação), 3 (RabbitMQ) e 4 (Kafka) |
| [ADR-007](adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) | JWT RS256 emitido pelo agendamento e verificado pelo histórico | O agendamento troca usuário e senha (Basic) por um JWT RS256 assinado com a chave privada; o histórico o verifica só com a chave pública. | 1 |
| [ADR-008](adr/ADR-008-historico-como-modelo-de-leitura.md) | Histórico como modelo de leitura alimentado por eventos (CQRS leve) | O histórico é uma cópia de leitura em banco próprio, atualizada por upsert a partir dos anúncios e com descarte por versão; a consistência é eventual. | 4 |
| [ADR-009](adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) | Caixa de saída transacional e publicação após o commit | O anúncio é gravado na mesma transação da consulta (caixa de saída) e publicado depois do commit, uma entrega por canal, com varredura a cada 5 s. | 2 (5: métricas e expurgo) |
| [ADR-010](adr/ADR-010-consumidores-idempotentes.md) | Consumidores idempotentes | Todo anúncio carrega um `eventId` gerado na origem; as notificações deduplicam pelo `_id` derivado e o histórico pela versão da consulta. | 3 e 4 |
| [ADR-011](adr/ADR-011-interpretacao-das-permissoes.md) | Interpretação das permissões do enunciado | "Editar o histórico" é registrar o atendimento, exclusivo do médico, no agendamento; o paciente só vê as próprias consultas, pelo token. | 1 a 4 (um teste por linha da matriz) |
| [ADR-012](adr/ADR-012-spring-boot-4-2.md) | Spring Boot 4.2.0 e Java 21 | Spring Boot 4.2.0 com Java 21, e não a geração 3 das aulas: a 3.5 parou de receber correções gratuitas, e a DSL de segurança das aulas vale igual. | 0 |
| [ADR-013](adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) | Identidade: perfis por tabela de papéis, cadastro por tipo de pessoa e autoria por referência | Um perfil por usuário em tabela de papéis, um cadastro por tipo de pessoa, e a autoria das escritas por referência ao usuário, não por texto. | 1 |
| [ADR-014](adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) | Notificação tipada, e o atendimento em tabela própria | A notificação tem tipo (confirmação, alteração, cancelamento, lembrete) e o atendimento clínico fica em tabela própria, separado da consulta. | 2 (atendimento) e 3 (notificação) |
| [ADR-015](adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) | Um banco independente por serviço, e MongoDB nas notificações | Um banco por serviço, sem credencial compartilhada: PostgreSQL no agendamento e no histórico, MongoDB nas notificações. | 0 (compose), 1, 3 e 4 |
| [ADR-016](adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md) | Suíte de testes completa e verde ao fim de cada sprint | Nenhuma sprint fecha sem testes de unidade, de arquitetura e de integração para cada situação de cada funcionalidade entregue até ali, verdes local e no CI. | 1 a 6 |
| [ADR-017](adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md) | Collection e prints do Postman ao fim de cada sprint | A pasta `postman/` tem uma requisição por situação de cada endpoint disponível, com verificações, e um print de cada resposta da execução real. | 1 a 6 |
| [ADR-018](adr/ADR-018-codigo-em-ingles.md) | Código em inglês | Todo nome que o código define fica em inglês, pelo glossário do ADR; comentários, mensagens e documentação ficam em português. | 1 (aplicado ao fechamento) a 6 |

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
| RNF1 | Senhas só em BCrypt; chave privada fora do repositório | Teste de hash e a verificação de segredos do CI (arquivo de chave ou cabeçalho PEM rastreado reprova o build) |
| RNF2 | Tudo sobe com `docker compose up --build` em máquina limpa | Primeiro ensaio feito na Sprint 1 ([relatório](sprints/sprint-1-relatorio.md#3-ensaio-do-quickstart)); ensaio final em máquina limpa na Sprint 6 |
| RNF3 | Mensagens, filas e tópico duráveis; nada se perde se um broker reiniciar | Reiniciar cada broker com mensagens pendentes |
| RNF4 | `/actuator/health` e `/actuator/prometheus` em cada serviço | Collection |
| RNF5 | Erros REST em `ProblemDetail`; erros GraphQL com `BAD_REQUEST`, `FORBIDDEN`, `NOT_FOUND`; nunca stack trace | Testes de integração |
| RNF6 | Nenhum alerta alto no OWASP ZAP baseline | Relatório no repositório |
| RNF7 | A arquitetura de cada serviço é verificada no build | 57 regras ArchUnit em `mvn verify` (30 + 15 + 12) |
| RNF8 | O banco do histórico é reconstruível pelo tópico compactado | Apagar o banco, voltar o offset e comparar |

### Parâmetros técnicos

Fixados na revisão final da Sprint 0; o detalhe de cada um está no DAS do serviço. SLA, RTO, RPO e
volume continuam a definir com stakeholders.

| Onde | Parâmetro | Valor | Detalhe |
| --- | --- | --- | --- |
| Caixa de saída (agendamento) | Varredura de cada canal | a cada 5 s, lote de até 100, em ordem de `occurred_at` | [DAS do agendamento](DAS/DAS-agendamento.md#63-parâmetros-fixados) |
| Caixa de saída (agendamento) | Tentativas por entrega | sem limite; alerta a partir da 10.ª | idem |
| Caixa de saída (agendamento) | Retenção das entregas publicadas | 7 dias, expurgo diário (Sprint 5) | idem |
| Listener Kafka (histórico) | Tentativas antes do `.DLT` | 3, com espera de 1 s, 2 s e 4 s | [DAS do histórico](DAS/DAS-historico.md#63-parâmetros-fixados) |
| Listener RabbitMQ (notificações) | Tentativas antes da DLQ | 3, com espera de 1 s, 2 s e 4 s | [DAS das notificações](DAS/DAS-notificacoes.md#63-parâmetros-fixados) |
| Envio de e-mail (notificações) | Timeout, retry e circuit breaker | 5 s; até 2 repetições com 2 s; abre com 50 % de falha em 10 chamadas, 30 s aberto | idem |
| Envio de e-mail (notificações) | Tentativas por notificação | 3 ciclos do agendador (1 por minuto), depois `FAILED` | idem |
| Reprocessamento | DLT do Kafka e DLQ do RabbitMQ | manual, pelo Kafka UI e pelo painel do RabbitMQ, documentado no README (Sprint 5) | [DAS do sistema](DAS/DAS-sistema-distribuido.md#73-parâmetros-fixados) |

### Riscos e pendências

Reunidos dos DAS (seções de riscos e pendências) e da [auditoria](auditoria/auditoria-da-concepcao.md#6-pendências).
Cada um tem uma sprint para ser resolvido. A subida real do compose, pendente desde a Sprint 0,
foi resolvida na Sprint 1 ([relatório](sprints/sprint-1-relatorio.md#3-ensaio-do-quickstart)).

| Item | Origem | Resolver em | Como |
| --- | --- | --- | --- |
| REST no agendamento e uso dos dois brokers frente ao enunciado | [ADR-005](adr/ADR-005-rest-no-agendamento-graphql-no-historico.md), [ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | antes da Sprint 2 | Confirmar com o professor (lives ou Discord) |
| Varredura concorrente da caixa de saída com mais de uma instância | [DAS do agendamento 7](DAS/DAS-agendamento.md#7-riscos-e-pontos-de-atenção) | Sprint 2 | Linhas reservadas com `FOR UPDATE SKIP LOCKED` |
| Anúncio grande por causa das observações clínicas | idem | Sprint 2 | Limite de 4000 caracteres nas observações |
| Mongock com o Spring Data da geração 4 | [DAS das notificações 7](DAS/DAS-notificacoes.md#7-riscos-e-pontos-de-atenção) | Sprint 3 | Provar com Testcontainers; se falhar, `MongoTemplate` num `ApplicationRunner` e um ADR novo |
| Notificação presa em `SENDING` se o serviço cair após o envio | idem | Sprint 3 | Escolher entre perder ou duplicar um aviso raro |
| Retenção de dados pessoais no tópico e nas notificações | [DAS do sistema 8](DAS/DAS-sistema-distribuido.md#8-riscos-e-pontos-de-atenção) | A definir com stakeholders | — |

## Contratos

### Token

Emitido pelo agendamento, assinado com RS256, validade de 1 hora
([ADR-007](adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)):

| Claim | Conteúdo |
| --- | --- |
| `sub` | login |
| `uid` | identificação do usuário — a autoria por referência |
| `roles` | `["DOCTOR"]`, `["NURSE"]` ou `["PATIENT"]`, sem prefixo |
| `patientId` | só para PATIENT |
| `iss` | `scheduling-service` |
| `exp` | emissão + 1 h |

### REST do agendamento

| Método e rota | Operação | Perfis | Sucesso | Spec |
| --- | --- | --- | --- | --- |
| `POST /api/v1/auth/token` (Basic) | obter token | todos | 200 | F1 |
| `POST /api/v1/appointments` | agendar | DOCTOR, NURSE | 201 + `Location` + `ETag` | F2 |
| `GET /api/v1/appointments/{id}` | ler uma consulta | DOCTOR, NURSE | 200 + `ETag` | F2 |
| `PATCH /api/v1/appointments/{id}` | remarcar e/ou trocar o médico | DOCTOR, NURSE | 200 + `ETag` | F3 |
| `POST /api/v1/appointments/{id}/cancellation` | cancelar | DOCTOR, NURSE | 200 + `ETag` | F3 |
| `POST /api/v1/appointments/{id}/encounter` | registrar atendimento | DOCTOR | 200 + `ETag` | F3 |

As três operações sobre consulta existente exigem `If-Match: "<version>"`.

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
  "type": "https://hospital.example/problems/schedule-conflict",
  "title": "Conflito de agenda",
  "status": 409,
  "detail": "O médico já tem consulta em 2026-12-20T14:30:00-03:00",
  "instance": "/api/v1/appointments"
}
```

Exemplo de agendamento:

```http
POST /api/v1/appointments
Authorization: Bearer <token>
Content-Type: application/json

{ "patientId": "3a7e…", "doctorId": "c42b…", "scheduledAt": "2026-12-20T14:30:00-03:00", "reason": "Retorno" }
```

```http
HTTP/1.1 201 Created
Location: /api/v1/appointments/9f1c…
ETag: "1"
```

### GraphQL do histórico

```graphql
type Query {
  patientHistory(patientId: ID!, period: Period = ALL,
                 page: Int = 0, size: Int = 20): HistoryPage!
  myAppointments(period: Period = UPCOMING): [AppointmentHistory!]!
}

enum Period { ALL UPCOMING PAST }

type HistoryPage {
  items: [AppointmentHistory!]!
  total: Int!
  page: Int!
  hasNext: Boolean!
}

type AppointmentHistory {
  appointmentId: ID!
  scheduledAt: DateTime!
  status: String!
  doctor: DoctorHistory!     # resolvido em lote (@BatchMapping) — F5 FR-014
  reason: String
  notes: String          # chega pelo anúncio appointment.completed
  cancellationReason: String   # chega pelo anúncio appointment.cancelled
  registeredByName: String!
}

type DoctorHistory {
  doctorId: ID!
  name: String!
  specialty: String
}

scalar DateTime
```

Sem `type Mutation`: o histórico só é escrito pelos anúncios (F5 FR-016).

### Eventos

O mesmo anúncio sai por dois canais ([ADR-006](adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)):

| Item | Kafka — histórico | RabbitMQ — notificações |
| --- | --- | --- |
| Destino | tópico `hospital.appointments.events` (3 partições, `cleanup.policy=compact`) | exchange `hospital.appointments` (topic, durável) |
| Chave / roteamento | chave `appointmentId` | routing keys `appointment.scheduled`, `appointment.rescheduled`, `appointment.cancelled`, `appointment.completed` |
| Consumidor | grupo `history-service` | fila `notification.appointments`, binding `appointment.*` |
| Mensagens mortas | `hospital.appointments.events.DLT` | `notification.appointments.dlq`, via `hospital.appointments.dlx` (direct) |
| Cabeçalhos | `eventId`, `type` | `eventId`, `type`, `contentType=application/json` |
| Formato | JSON | JSON, mensagem persistente |

```json
{
  "eventId": "5b0d6f3e-8a51-4f7b-9f0e-2a1c7d9e4b10",
  "type": "APPOINTMENT_SCHEDULED",
  "occurredAt": "2026-12-16T18:00:00Z",
  "appointmentId": "9f1c…",
  "version": 1,
  "patientId": "3a7e…",
  "patientName": "Maria Souza",
  "patientEmail": "maria@exemplo.com",
  "doctorId": "c42b…",
  "doctorName": "Dr. Gregory House",
  "doctorSpecialty": "Clínica médica",
  "scheduledAt": "2026-12-20T14:30:00-03:00",
  "status": "SCHEDULED",
  "reason": "Retorno",
  "notes": null,
  "cancellationReason": null,
  "registeredBy": { "userId": "7d10…", "name": "Enf. Ana Lima", "role": "NURSE" }
}
```

O anúncio carrega tudo o que os consumidores exibem (*event-carried state transfer*), porque
nenhum deles pode chamar o agendamento. `version` deixa o histórico descartar anúncio fora de
ordem; `eventId` deixa os dois consumidores descartarem entrega repetida. A correspondência
campo a campo com as colunas e documentos está em [`db/`](db/README.md).

## Roadmap por sprints

Os sprints 1 a 3 são o caminho crítico (segurança, agendamento, mensageria) e cobrem os
requisitos obrigatórios. Cada sprint começa pelo `plan.md` e termina numa definição de pronto
verificável. Desde a Sprint 1, toda sprint fecha também com a matriz de situações e os testes de
cada uma ([ADR-016](adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)) e com a
collection e os prints em dia ([ADR-017](adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)). Todo nome de
código novo nasce em inglês, pelo glossário do [ADR-018](adr/ADR-018-codigo-em-ingles.md).

### Sprint 0 — Concepção (concluída em 2026-12-18)

Objetivo: a abordagem do projeto decidida e documentada antes de qualquer código de funcionalidade.

- [x] Reunir as referências no repositório: e-books das Fases 1 a 3, projetos de referência e normas ([`referencias/`](referencias/README.md))
- [x] Escrever a constituição 2.0.0: arquitetura por serviço verificada em build, um banco por serviço, Kafka no histórico e RabbitMQ nas notificações
- [x] Registrar e aceitar ADR-001 a ADR-015, cada um com resumo de uma linha, alternativas e referências
- [x] Escrever F1 a F6 com códigos de critério, o serviço de cada funcionalidade e as aulas de apoio
- [x] Modelar os dados por serviço em `docs/db` (DBML e imagens), com a caixa de saída por canal
- [x] Escrever este roadmap, os documentos de arquitetura, os DAS, os diagramas C4 e a auditoria da concepção
- [x] Escrever a infraestrutura local (`docker-compose.yml`, validado com `docker compose config`), o `pom.xml` pai e o CI, verde no GitHub
- [x] Criar os três módulos na arquitetura de cada um, com todas as dependências da stack e os pacotes documentados (`package-info`)
- [x] Modelar a arquitetura em ArchUnit: 28 regras no agendamento, 14 no histórico, 12 nas notificações
- [x] Fixar os parâmetros técnicos da caixa de saída, dos listeners e do envio de e-mail ([parâmetros](#parâmetros-técnicos))
- [x] Finalizar os DAS (versão 1.0) com o resumo para o arquiteto e o modelo de dados sem pontos em aberto
- [x] Tirar os e-books das aulas do Git (`.gitignore`), mantendo o histórico

Pronto quando: `mvn verify` passa nos três módulos com as regras ArchUnit, aqui e no CI; uma
violação proposital quebra o build; `docker compose config` aceita o ambiente; e todo link interno
resolve. A subida real do compose passou para a Sprint 1: o Docker não estava em execução na
conferência.

### Sprint 1 — Segurança (F1)

Objetivo: ninguém entra sem token, e os três serviços sobem no compose.

- [x] `plan.md` de F1, com serviço e camada de cada classe, pesquisa, modelo, contratos e quickstart ([`specs/001-autenticacao`](../specs/001-autenticacao/plan.md))
- [x] `tasks.md` de F1: 56 tarefas por história, cada critério com o seu teste ([`tasks.md`](../specs/001-autenticacao/tasks.md))
- [x] `Dockerfile` com um alvo por serviço; serviços no compose (portas 8081, 8082, 8083)
- [x] Ensaiar `docker compose up` com os bancos, os dois brokers e os três serviços (pendência da Sprint 0; [relatório](sprints/sprint-1-relatorio.md#3-ensaio-do-quickstart))
- [x] Teste de contexto de cada serviço com Testcontainers (sobe com o banco; os brokers entram nos testes das Sprints 2 a 4, com os produtores e consumidores)
- [x] Agendamento — domínio `User` e `Role` (as pessoas entram no domínio com a F2; as tabelas e a carga, já na `V1`); porta `ICredentialReader`; `LoadCredentialUseCase` e `IssueTokenUseCase`
- [x] Agendamento — `V1__identity_and_people.sql` com perfis, cadastros e usuários de demonstração em BCrypt
- [x] Agendamento — `UserDetailsService` na infraestrutura chamando o adapter; duas cadeias de filtros (Basic só no `/auth/token`, JWT no resto)
- [x] Agendamento — `JwtTokenEncoder` (Nimbus) atrás de `ITokenEncoder`; chaves RSA geradas com OpenSSL e montadas por volume
- [x] Histórico — resource server com a chave pública, sem tabela de usuários (F1 FR-011)
- [x] README — gerar o par RSA com OpenSSL em `certs/`: a privada só no agendamento, a pública só no histórico
- [x] Matriz de permissões como código (`Permissions`), aplicada pelos `*RestController` de F2 e F3 quando eles existirem
- [x] Três regras ArchUnit novas: `@PreAuthorize` só nos `*RestController`, `UserDetailsService` só na segurança da API, histórico sem cadastro de usuários (57 no total)
- [x] Testes F1 CA1–CA14 nos dois serviços (CA11–CA13 sobre a regra de autorização; de ponta a ponta nas Sprints 2 e 3)
- [x] Validação de ponta a ponta: collection do Postman antecipada (34 requisições), um print por resposta, correção do 405 na rota do token e do 404, testes do perfil `local` e a matriz de situações ([relatório, seção 8](sprints/sprint-1-relatorio.md#8-validação-de-ponta-a-ponta))

Pronto quando: todos os critérios de F1 passam, os três serviços sobem no compose e as regras ArchUnit e o CI continuam verdes.
Fechamento: [relatório da Sprint 1](sprints/sprint-1-relatorio.md).

### Sprint 2 — Agendamento REST (F2, F3)

[Relatório de implementação e testes](sprints/sprint-2-relatorio.md)

Objetivo: médicos e enfermeiros criam e alteram consultas pela API REST, com as regras no domínio.

- [ ] Confirmar com o professor a leitura do ADR-005 e o uso dos dois brokers ([riscos](#riscos-e-pendências))
- [x] `plan.md` e `tasks.md` de F2 e F3
- [x] Domínio `Appointment` com transições (FR-013 da F3) e `Encounter` no mesmo agregado ([ADR-014](adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md)); exceções de domínio; limite de tamanho das observações
- [x] Use cases `ScheduleAppointment`, `FindAppointment`, `RescheduleAppointment`, `CancelAppointment`, `RecordEncounter`
- [x] `V2__appointment_and_encounter.sql` com índice único parcial da RN2; `V3__published_event.sql` com `published_event` e `event_delivery`
- [x] Caixa de saída: anúncio e entregas por canal na mesma unidade; publicação após o commit; uma varredura por canal a cada 5 s, lote de até 100 com `FOR UPDATE SKIP LOCKED`
- [x] Publicadores `AnnouncementPublisherKafka` (`infrastructure.messaging.kafka`, chave `appointmentId`, com teste que confere a chave) e `AnnouncementPublisherRabbit` (`infrastructure.messaging.rabbitmq`)
- [x] `AppointmentRestController` com `@PreAuthorize`, `ETag`/`If-Match`, `ProblemDetail` e springdoc
- [x] Testes de unidade do domínio e dos use cases sem Spring; MockMvc por perfil; Testcontainers para a persistência

Pronto quando: F2 e F3 passam, a matriz de permissões do agendamento está coberta e o Swagger UI
mostra as seis operações.

### Sprint 3 — Mensageria e notificações (F4)

Objetivo: agendar ou alterar uma consulta gera e-mail no Mailpit, sem acoplar os serviços.

- [ ] `plan.md` e `tasks.md` de F4
- [ ] Topologia como `@Bean`: exchange, filas, bindings, DLX e DLQ
- [ ] `AppointmentAnnouncementListener` (messaging) → `NotificationService` → `NotificationRepository` (MongoDB), gravando avisos tipados: `CONFIRMATION`, `CHANGE`, `CANCELLATION`, `REMINDER_24H` ([ADR-014](adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md))
- [ ] Provar o Mongock com Testcontainers; depois, changelogs com validadores `$jsonSchema`, índice único parcial do lembrete e TTL de `processed_event`
- [ ] `ReminderScheduler` a cada minuto e `DispatchService`, reservando por `findOneAndUpdate` (PENDING → SENDING); decidir o tratamento do que fica preso em `SENDING`
- [ ] `EmailSender` com timeout de 5 s, `Retry` e circuit breaker do Resilience4j; `FAILED` depois de 3 ciclos ([parâmetros](#parâmetros-técnicos))
- [ ] Retry do listener (3 tentativas: 1, 2 e 4 s) e rejeição sem reenfileirar para a DLQ
- [ ] Testes com Testcontainers (RabbitMQ + MongoDB) e Awaitility

Pronto quando: "agendar, ver o e-mail, parar o serviço, agendar de novo, religar e ver o segundo
e-mail" funciona, e derrubar o Mailpit não derruba o serviço: os avisos ficam `PENDING` e saem
quando ele volta.

### Sprint 4 — Histórico GraphQL (F5)

Objetivo: consultas flexíveis sobre o histórico, inclusive "só as futuras".

- [ ] `plan.md` e `tasks.md` de F5
- [ ] `V1__appointment_history.sql`; entidades `AppointmentHistory`, `PatientHistory`, `DoctorHistory`
- [ ] Tópico compactado e DLT declarados como `@Bean` (`NewTopic`)
- [ ] `AppointmentAnnouncementListener` (`@KafkaListener`, grupo `history-service`) → `HistoryUpdateService`: upsert por consulta, descartando versão menor ou igual; offset confirmado manualmente após o commit; 3 tentativas (1, 2 e 4 s) e depois `.DLT`
- [ ] Teste de reconstrução: apagar o banco, voltar o offset, comparar (F5 CA17)
- [ ] `HistoryGraphQlController` com `@QueryMapping` e `@BatchMapping`, sem regra de negócio
- [ ] `HistoryService` com a regra do PATIENT (identificação lida do token)
- [ ] `GraphQlExceptionResolver` (`DataFetcherExceptionResolverAdapter`) para `BAD_REQUEST`, `FORBIDDEN`, `NOT_FOUND`
- [ ] Testes com `HttpGraphQlTester`, incluindo o que conta consultas ao banco

Pronto quando: F5 passa, a consulta "só futuras" responde no GraphiQL e o histórico se
reconstrói a partir do tópico.

### Sprint 5 — Resiliência e observabilidade (F6, parte 1)

Objetivo: o sistema degrada com controle e dá para ver o que acontece.

- [ ] Actuator `health`, `info`, `prometheus` nos três, com saúde do banco e do broker de cada serviço
- [ ] Métricas: entregas pendentes e atrasadas da caixa de saída (alerta a partir da 10.ª tentativa), *consumer lag* do histórico, notificações por estado e estado do circuito do SMTP
- [ ] Expurgo diário das entregas `PUBLISHED` com mais de 7 dias
- [ ] Procedimentos de reprocessamento no README: DLT pelo Kafka UI, DLQ pelo painel do RabbitMQ
- [ ] Logs com `appointmentId` e `eventId` no MDC
- [ ] Opcional: Prometheus e Grafana no compose; gateway na frente dos serviços

Pronto quando: uma entrega atrasada e uma mensagem na DLQ, provocadas de propósito, aparecem nas
métricas e são recuperadas pelos procedimentos do README.

### Sprint 6 — Qualidade e entrega (F6, parte 2)

Objetivo: um professor clona, sobe e valida cada requisito em menos de 15 minutos.

- [ ] Collection Postman: conferência final num Postman recém-instalado. Ela cresce sprint a sprint desde a Sprint 1 (ADR-017), com os 412 e 428 da Sprint 2 e o GraphQL da Sprint 4
- [ ] README completo (roteiro abaixo)
- [ ] OWASP ZAP baseline contra o agendamento; relatório no repositório
- [ ] Conferir a F6 FR-013: busca de segredos em todo o histórico e de dado pessoal na versão entregue e nos commits desde 2026-12-18
- [ ] Revisão contra o checklist de entrega; tag `v1.0.0`

Pronto quando: um clone novo em outra máquina roda de ponta a ponta só com o README.

## Testes e entregáveis

Cada critério de aceite tem ao menos um teste com o código no nome, por exemplo
`F3_CA6_nurseCannotRecordEncounter`.

| Tipo | Ferramenta | Serviço | O que cobre |
| --- | --- | --- | --- |
| Arquitetura | ArchUnit | os três | Regra de dependência (limpa), camadas (histórico e notificações) |
| Unidade | JUnit 5, Mockito, AssertJ | agendamento | Entidades, objetos de valor e use cases, sem Spring |
| Unidade | JUnit 5, Mockito | histórico, notificações | Services, mappers, cálculo do `sendAt` |
| API REST e segurança | MockMvc, spring-security-test | agendamento | Matriz de permissões, códigos HTTP, `ETag`/`If-Match` |
| GraphQL | `HttpGraphQlTester` | histórico | Queries, períodos, regra do paciente, códigos de erro, N+1 |
| Persistência | Testcontainers PostgreSQL e MongoDB | os três | Migrações, índices, `@Version`, upsert |
| Mensageria | Testcontainers Kafka e RabbitMQ, Awaitility | os três | Publicação por canal após o commit, ordem por consulta, consumo, duplicado, DLQ e DLT |
| Segurança dinâmica | OWASP ZAP baseline | agendamento | Cabeçalhos, exposição de erro |

Exemplo:

```java
@Test
void F3_CA6_nurseCannotRecordEncounter() throws Exception {
    mvc.perform(post("/api/v1/appointments/{id}/encounter", appointmentId)
            .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_NURSE")))
            .header("If-Match", "\"1\"")
            .contentType(APPLICATION_JSON)
            .content("""
                { "notes": "ok" }
                """))
       .andExpect(status().isForbidden());
}
```

### Collection Postman

Existe desde a Sprint 1 e cresce a cada sprint
([ADR-017](adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md); roteiro em
[`postman/README.md`](../postman/README.md)):

- Ambiente com `schedulingUrl`, `notificationUrl`, `historyUrl`, as senhas de demonstração,
  um token por perfil (`doctorToken`, `nurseToken`, `patientToken`), `appointmentId` e, a
  partir da Sprint 2, `etag`.
- "0. Autenticação": um `POST /api/v1/auth/token` por perfil, salvando o token.
- "1. Médico", "2. Enfermeiro", "3. Paciente": REST no agendamento, GraphQL no histórico.
- "4. Cenários negativos": credenciais erradas, sem token, token adulterado, de outra chave e
  expirado (Sprint 1); paciente lendo histórico alheio (Sprint 4); `If-Match` desatualizado (412)
  e ausente (428) (Sprint 2).
- "5. Dados inconsistentes" (com preparo) e "6. Operação" (Actuator e documentação no perfil
  `local`).
- Exportada em `postman/hospital.postman_collection.json` e `postman/local.postman_environment.json`;
  executada por `postman/tools/run.sh` e fotografada por
  `postman/tools/generate-prints.py`, um print por requisição.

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
