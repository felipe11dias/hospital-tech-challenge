# Sistema Hospitalar — Tech Challenge Fase 3

Backend hospitalar em **três microsserviços Spring Boot**, cada um com a arquitetura adequada ao
seu problema e com banco próprio, integrados só por eventos — **Kafka** para o histórico,
**RabbitMQ** para as notificações:

| Serviço | Faz | Arquitetura | API | Banco |
| --- | --- | --- | --- | --- |
| `agendamento-service` | Autentica, emite o token, agenda, altera, cancela, registra o atendimento | **Arquitetura Limpa** | **REST** | PostgreSQL |
| `historico-service` | Responde consultas flexíveis sobre o histórico | **Camadas** | **GraphQL** (só leitura) | PostgreSQL |
| `notificacao-service` | Envia confirmação imediata e lembrete de 24 h | **Camadas** | nenhuma | MongoDB |

O projeto é desenvolvido por **SDD (Spec-Driven Development)**: nenhuma linha de código de
produção antes da especificação e do plano que ela implementa. A governança está em
[`.specify/memory/constitution.md`](.specify/memory/constitution.md), as especificações em
[`specs/`](specs/constitution.md) e o plano em [`docs/roadmap.md`](docs/roadmap.md).

> **Estado atual: Sprint 0 (concepção) concluída em 2026-12-18.** O repositório tem a
> documentação completa — constituição 2.0.0, 15 ADRs, specs F1 a F6, roadmap, arquitetura e DAS
> por serviço, diagramas C4, modelo de dados e as [referências](docs/referencias/README.md) (aulas
> da Pós-Tech, projetos de referência e normas) — e a infraestrutura local (bancos, Kafka,
> RabbitMQ, Mailpit) e os três serviços em esqueleto, cada um com as regras ArchUnit da sua
> arquitetura (54 regras, verdes em `mvn verify`). As funcionalidades começam na Sprint 1. A
> conferência da concepção está na
> [auditoria](docs/auditoria/auditoria-da-concepcao.md).

## 1. O que é o sistema e quais requisitos atende

| Requisito do enunciado | Como este projeto atende | Spec | Sprint |
| --- | --- | --- | --- |
| Autenticação com Spring Security e acesso por perfil | HTTP Basic troca credenciais por JWT RS256 emitido pelo agendamento; o histórico verifica só com a chave pública | [F1](specs/001-autenticacao/spec.md) | 1 |
| Médico vê e edita histórico; enfermeiro registra consultas e acessa histórico; paciente vê só as suas | Matriz de permissões, cada linha com teste automatizado | [F1](specs/001-autenticacao/spec.md#matriz-de-permissões) | 1 a 4 |
| GraphQL para histórico (todos os atendimentos ou só os futuros) | `historicoPaciente` e `minhasConsultas` com `periodo: TODAS \| FUTURAS \| PASSADAS` | [F5](specs/005-historico-graphql/spec.md) | 4 |
| Separação em mais de um serviço | Agendamento, notificações e histórico, cada um com banco próprio e sem chamada síncrona entre eles | todas | 1 a 4 |
| Assíncrono com RabbitMQ ou Kafka | Kafka para o histórico (ordem por consulta, tópico reconstruível) e RabbitMQ para as notificações (fila, retry, DLQ), com caixa de saída por canal | [F2](specs/002-agendar-consulta/spec.md), [F4](specs/004-notificacao/spec.md) | 2 e 3 |
| Documentação, collection Postman, repositório aberto | README, Swagger UI, GraphiQL, collection versionada, documento de arquitetura por serviço | [F6](specs/006-operabilidade/spec.md) | 6 |

## 2. Arquitetura

O **agendamento** é o único serviço que escreve consultas. A cada mudança ele grava um anúncio
na mesma transação e o publica depois do commit; notificações e histórico reagem sem saber que
ele existe. Se um deles cair, o agendamento continua e as mensagens esperam no broker; se um
broker cair, o outro canal segue normalmente.

```text
                         ┌───────────────────────────────┐
  Basic → JWT, comandos  │ agendamento-service :8081     │── db-agendamento (PostgreSQL :5433)
 ──────────────────────► │ Arquitetura Limpa · REST      │   evento_publicado + evento_entrega
                         └──────────────┬────────────────┘
                                        │ caixa de saída, uma entrega por canal
                       ┌────────────────┴─────────────────┐
                       ▼                                  ▼
       Kafka hospital.consultas.eventos       RabbitMQ hospital.consultas
       compactado · chave consultaId          topic · consulta.*
                       │                                  │
                       ▼                                  ▼
          ┌──────────────────────────┐    ┌──────────────────────────┐
          │ historico-service :8083  │    │ notificacao-service :8082│
          │ camadas · GraphQL        │    │ camadas · sem API        │
          └───────┬──────────────────┘    └───────┬──────────────────┘
                  │          ▲                    │
   db-historico (PostgreSQL :5435)     db-notificacao (MongoDB :27017) · Mailpit :8025
                             │
                  JWT, queries GraphQL

   Mensagens mortas: hospital.consultas.eventos.DLT (Kafka) · notificacao.consultas.dlq (RabbitMQ)
```

A arquitetura interna de cada serviço — camadas, fluxo de uma requisição, padrões, regras
ArchUnit — está em [`docs/arquitetura/`](docs/arquitetura/README.md):

- [Agendamento — Arquitetura Limpa](docs/arquitetura/agendamento-arquitetura-limpa.md)
- [Histórico — camadas, com GraphQL](docs/arquitetura/historico-camadas.md)
- [Notificações — camadas](docs/arquitetura/notificacao-camadas.md)

O fluxo de ponta a ponta de um agendamento está no [roadmap](docs/roadmap.md#fluxo-de-ponta-a-ponta-agendar-uma-consulta).

Os documentos de arquitetura de software (DAS), com os diagramas C4 em [`docs/c4/`](docs/c4/):

- [Sistema distribuído](docs/DAS/DAS-sistema-distribuido.md) — os três serviços, os dois brokers, falhas e consistência
- [Agendamento](docs/DAS/DAS-agendamento.md) · [Histórico](docs/DAS/DAS-historico.md) · [Notificações](docs/DAS/DAS-notificacoes.md)

### Modelo de dados

Cada serviço é dono do seu banco, e nenhuma chave estrangeira atravessa a fronteira — o que
cruza é o identificador que viaja no anúncio. PostgreSQL no agendamento e no histórico, MongoDB
nas notificações ([ADR-015](docs/adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)).

![Modelo de dados — modelo final, três bancos](docs/db/images/v4-modelo-final.svg)

A modelagem está em [`docs/db/`](docs/db/README.md), em quatro versões que acompanham as sprints.

## 3. Como rodar

### Pré-requisitos

- **Docker** e **Docker Compose**.
- Para rodar o build fora do Docker: JDK 21 (o Maven vem pelo wrapper `./mvnw`).

### Subir a infraestrutura (estado atual)

```powershell
docker compose up -d
```

Sobe os três bancos, o Kafka e a sua interface, o RabbitMQ e o Mailpit. Os três serviços entram no compose na Sprint 1, com
o `Dockerfile` e a geração do par de chaves RSA documentada aqui.

### Portas

| Componente | Porta | Endereço |
| --- | --- | --- |
| agendamento-service | 8081 | `./mvnw -pl agendamento-service spring-boot:run`; no compose a partir da Sprint 1 |
| notificacao-service | 8082 | `./mvnw -pl notificacao-service spring-boot:run`; no compose a partir da Sprint 1 |
| historico-service | 8083 | `./mvnw -pl historico-service spring-boot:run`; no compose a partir da Sprint 1 |
| Kafka (cliente) | 9092 | — |
| Kafka (interface) | 8090 | http://localhost:8090 |
| RabbitMQ (painel) | 15672 | http://localhost:15672 (guest / guest) |
| Mailpit (caixa de entrada) | 8025 | http://localhost:8025 |
| PostgreSQL agendamento | 5433 | — |
| MongoDB notificações | 27017 | — |
| PostgreSQL histórico | 5435 | — |

Para mudar usuário e senha dos bancos ou do broker, copie [`.env.example`](.env.example) para
`.env`. Para mudar as portas, altere o lado esquerdo dos mapeamentos em
[`docker-compose.yml`](docker-compose.yml).

### Derrubar

```powershell
docker compose down -v
```

## 4. Usuários de demonstração

Entram na Sprint 1, com a migração da F1 (senhas em BCrypt):

| Usuário | Perfil | Senha |
| --- | --- | --- |
| `dr.house` | MEDICO | definida na Sprint 1 |
| `enf.ana` | ENFERMEIRO | definida na Sprint 1 |
| `paciente.maria` | PACIENTE | definida na Sprint 1 |

## 5. Endpoints

### Agendamento — REST (Sprints 1 e 2)

| Método e rota | Operação | Perfis |
| --- | --- | --- |
| `POST /api/v1/auth/token` (HTTP Basic) | obter token | todos |
| `POST /api/v1/consultas` | agendar | MEDICO, ENFERMEIRO |
| `GET /api/v1/consultas/{id}` | ler uma consulta e a sua versão | MEDICO, ENFERMEIRO |
| `PATCH /api/v1/consultas/{id}` | remarcar ou trocar o médico | MEDICO, ENFERMEIRO |
| `POST /api/v1/consultas/{id}/cancelamento` | cancelar | MEDICO, ENFERMEIRO |
| `POST /api/v1/consultas/{id}/atendimento` | registrar atendimento | MEDICO |

Edições exigem `If-Match` com a versão (`ETag`) da consulta: versão desatualizada → 412,
cabeçalho ausente → 428. Erros em `ProblemDetail` (RFC 9457). Documentação interativa no Swagger
UI do serviço.

### Histórico — GraphQL (Sprint 4)

```graphql
query {
  historicoPaciente(pacienteId: "3a7e…", periodo: FUTURAS, pagina: 0, tamanho: 20) {
    total temProxima
    itens { consultaId dataHora status medico { nome especialidade } motivo observacoes }
  }
}
```

`minhasConsultas(periodo)` é a consulta do PACIENTE, que usa a identificação de paciente do token.
O histórico não tem mutations: ele é alimentado pelos anúncios, com consistência eventual.

Os contratos completos — token, REST, GraphQL e eventos — estão no
[roadmap, seção Contratos](docs/roadmap.md#contratos).

### Em todos os serviços (a partir da Sprint 1)

`/actuator/health`, `/actuator/info` e `/actuator/prometheus`.

## 6. Mensageria

O mesmo anúncio sai por dois canais ([ADR-006](docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)):

| Item | Kafka — histórico | RabbitMQ — notificações |
| --- | --- | --- |
| Destino | tópico `hospital.consultas.eventos`, compactado | exchange `hospital.consultas` (topic) |
| Chave / roteamento | `consultaId` | `consulta.agendada`, `consulta.reagendada`, `consulta.cancelada`, `consulta.realizada` |
| Consumidor | grupo `historico-service` | fila `notificacao.consultas` |
| Mensagens mortas | `hospital.consultas.eventos.DLT` | `notificacao.consultas.dlq` |
| Onde ver | http://localhost:8090 | http://localhost:15672 |

Por que dois brokers: o histórico é uma projeção que precisa de ordem por consulta e de poder ser
reconstruída relendo o tópico; as notificações são tarefas que precisam de confirmação por
mensagem, retry e DLQ. E-mails no Mailpit (http://localhost:8025).

## 7. Decisões e interpretação das permissões

Quinze registros em [`docs/adr/`](docs/adr/README.md), cada um com as aulas e os projetos em que se apoia. Os que definem o desenho:

| ADR | Decisão |
| --- | --- |
| [ADR-001](docs/adr/ADR-001-separacao-em-tres-servicos.md) | Separação em três serviços, integrados só por eventos |
| [ADR-002](docs/adr/ADR-002-arquitetura-limpa-no-agendamento.md) | Arquitetura Limpa no agendamento |
| [ADR-003](docs/adr/ADR-003-camadas-no-historico.md) | Arquitetura em camadas, com GraphQL, no histórico |
| [ADR-004](docs/adr/ADR-004-camadas-no-notificacoes.md) | Camadas, sem API de negócio, nas notificações |
| [ADR-005](docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) | REST no agendamento, GraphQL somente no histórico |
| [ADR-006](docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | Kafka para o histórico, RabbitMQ para as notificações |
| [ADR-011](docs/adr/ADR-011-interpretacao-das-permissoes.md) | Interpretação das permissões do enunciado |

### Interpretação das permissões (importante para a avaliação)

O enunciado diz que médicos "podem visualizar e editar o histórico" e enfermeiros "podem
registrar consultas e acessar o histórico". Este projeto adota a leitura do
[ADR-011](docs/adr/ADR-011-interpretacao-das-permissoes.md):

- **Editar o histórico** = registrar o atendimento (observações clínicas e marcação de
  REALIZADA). **Exclusivo do MÉDICO.** Acontece no agendamento, dono das escritas, e chega ao
  histórico pelo anúncio `consulta.realizada`.
- **Registrar e modificar consultas** = agendar, remarcar, trocar o médico e cancelar. **MÉDICO e
  ENFERMEIRO.**
- **PACIENTE** só visualiza, no histórico, as consultas da identificação de paciente do seu
  token — nunca de argumento enviado pelo cliente.

**Sobre o estilo das APIs.** O enunciado agrupa o serviço de agendamento sob a seção de GraphQL.
Este projeto usa GraphQL onde o enunciado pede consultas flexíveis — o histórico — e REST para os
comandos do agendamento ([ADR-005](docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md)).

## 8. Testes

```powershell
./mvnw verify
```

Roda também na integração contínua a cada push ([`ci.yml`](.github/workflows/ci.yml)), junto com
a varredura de segredos. Já roda as **54 regras ArchUnit** que provam a arquitetura de cada
serviço — 28 no agendamento (`ArchitectureTest` e `InfrastructureModulesTest`), 14 no histórico e
12 nas notificações. A partir da Sprint 1 entram os testes de integração com Testcontainers, que
exigem o Docker rodando.

**Rastreabilidade** (Princípio II): cada critério de aceite tem ao menos um teste com o código do
critério no nome, no formato `F<n>_CA<m>_descricaoCurta` — por exemplo
`F3_CA6_enfermeiroNaoRegistraAtendimento`.

O relatório do OWASP ZAP baseline entra na Sprint 6.

## Estado por sprint

| Sprint | Objetivo | Estado |
| --- | --- | --- |
| 0 | Concepção: referências, constituição, ADRs e DAS aceitos, specs, roadmap, esqueletos com ArchUnit, infraestrutura | **concluída** (2026-12-18) |
| 1 | Segurança (F1), `Dockerfile` e serviços no compose | pendente |
| 2 | Agendamento REST (F2, F3) | pendente |
| 3 | Mensageria e notificações (F4), com a resiliência do envio de e-mail | pendente |
| 4 | Histórico GraphQL (F5) | pendente |
| 5 | Resiliência e observabilidade: métricas, expurgo e reprocessamento | pendente |
| 6 | Qualidade e entrega (F6) | pendente |

Relatório da Sprint 0: [`docs/sprints/sprint-0-relatorio.md`](docs/sprints/sprint-0-relatorio.md).

## Estrutura do repositório

```text
hospital-tech-challenge/
├── pom.xml                           # pom pai com os três módulos
├── agendamento-service/              # Arquitetura Limpa: domain, application, adapter, infrastructure
├── historico-service/                # camadas: controller, service, repository, entity...
├── notificacao-service/              # camadas: messaging, scheduler, service, repository, mail...
├── docker-compose.yml                # infraestrutura; os serviços entram na Sprint 1
├── .specify/memory/constitution.md   # governança (SDD)
├── specs/                            # F1 a F6: spec.md + checklists
└── docs/
    ├── roadmap.md                    # plano, contratos e sprints
    ├── adr/                          # ADR-001 a ADR-015
    ├── DAS/                          # documento de arquitetura: sistema e cada serviço
    ├── c4/                           # diagramas C4 (draw.io), níveis 1 a 3
    ├── arquitetura/                  # um documento por serviço
    ├── db/                           # modelo de dados por serviço
    ├── auditoria/                    # auditoria da concepção
    ├── referencias/                  # aulas, projetos de referência e normas
    ├── sprints/                      # relatório por sprint
    ├── sdd/                          # prompts do Spec Kit
    └── desafio/                      # enunciado da Fase 3
```

## Licença

[MIT](LICENSE).
