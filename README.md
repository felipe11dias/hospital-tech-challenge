# Sistema Hospitalar — Tech Challenge Fase 3

Backend hospitalar em **três microsserviços Spring Boot**, cada um com a arquitetura adequada ao
seu problema e com banco próprio, integrados só por eventos — **Kafka** para o histórico,
**RabbitMQ** para as notificações:

| Serviço | Faz | Arquitetura | API | Banco |
| --- | --- | --- | --- | --- |
| `scheduling-service` | Autentica, emite o token, agenda, altera, cancela, registra o atendimento | **Arquitetura Limpa** | **REST** | PostgreSQL |
| `history-service` | Responde consultas flexíveis sobre o histórico | **Camadas** | **GraphQL** (só leitura) | PostgreSQL |
| `notification-service` | Envia confirmação imediata e lembrete de 24 h | **Camadas** | nenhuma | MongoDB |

O projeto é desenvolvido por **SDD (Spec-Driven Development)**: nenhuma linha de código de
produção antes da especificação e do plano que ela implementa. A governança está em
[`.specify/memory/constitution.md`](.specify/memory/constitution.md), as especificações em
[`specs/`](specs/constitution.md) e o plano em [`docs/roadmap.md`](docs/roadmap.md).

> **Estado atual: Sprint 1 (segurança, F1) concluída em 2026-12-19.** O agendamento emite o
> token JWT RS256 para os três perfis, o histórico o verifica só com a chave pública, e os três
> serviços sobem no `docker compose` com os bancos e os dois brokers. O build roda os testes
> `F1_CA1` a `F1_CA14` e 57 regras ArchUnit. A [collection do Postman](postman/README.md) cobre
> cada situação dos endpoints de hoje, com um print de cada resposta, e a
> [aderência ao enunciado](docs/auditoria/aderencia-ao-enunciado.md) diz o que já está atendido.
> Consultas (F2, F3) chegam na Sprint 2. A Sprint 0
> entregou a documentação — constituição 2.0.0, 15 ADRs, specs F1 a F6, roadmap, arquitetura e DAS
> por serviço, diagramas C4, modelo de dados e as [referências](docs/referencias/README.md) —, e a
> conferência da concepção está na [auditoria](docs/auditoria/auditoria-da-concepcao.md).
> Relatórios: [Sprint 0](docs/sprints/sprint-0-relatorio.md) e
> [Sprint 1](docs/sprints/sprint-1-relatorio.md).

## 1. O que é o sistema e quais requisitos atende

| Requisito do enunciado | Como este projeto atende | Spec | Sprint |
| --- | --- | --- | --- |
| Autenticação com Spring Security e acesso por perfil | HTTP Basic troca credenciais por JWT RS256 emitido pelo agendamento; o histórico verifica só com a chave pública | [F1](specs/001-autenticacao/spec.md) | 1 |
| Médico vê e edita histórico; enfermeiro registra consultas e acessa histórico; paciente vê só as suas | Matriz de permissões, cada linha com teste automatizado | [F1](specs/001-autenticacao/spec.md#matriz-de-permissões) | 1 a 4 |
| GraphQL para histórico (todos os atendimentos ou só os futuros) | `patientHistory` e `myAppointments` com `period: ALL \| UPCOMING \| PAST` | [F5](specs/005-historico-graphql/spec.md) | 4 |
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
  Basic → JWT, comandos  │ scheduling-service :8081      │── db-scheduling (PostgreSQL :5433)
 ──────────────────────► │ Arquitetura Limpa · REST      │   published_event + event_delivery
                         └──────────────┬────────────────┘
                                        │ caixa de saída, uma entrega por canal
                       ┌────────────────┴─────────────────┐
                       ▼                                  ▼
       Kafka hospital.appointments.events       RabbitMQ hospital.appointments
       compactado · chave appointmentId          topic · appointment.*
                       │                                  │
                       ▼                                  ▼
          ┌──────────────────────────┐    ┌────────────────────────────┐
          │ history-service :8083    │    │ notification-service :8082 │
          │ camadas · GraphQL        │    │ camadas · sem API          │
          └───────┬──────────────────┘    └───────┬────────────────────┘
                  │          ▲                    │
   db-history (PostgreSQL :5435)     db-notification (MongoDB :27017) · Mailpit :8025
                             │
                  JWT, queries GraphQL

   Mensagens mortas: hospital.appointments.events.DLT (Kafka) · notification.appointments.dlq (RabbitMQ)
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
- **OpenSSL**, para gerar o par de chaves (no Windows, vem com o Git for Windows).
- Para rodar o build fora do Docker: JDK 21 (o Maven vem pelo wrapper `./mvnw`).

### 1. Gerar o par de chaves RSA (único passo manual)

O token é assinado com a chave privada, que fica **só no agendamento**; o histórico recebe **só
a pública** ([ADR-007](docs/adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)). Nenhuma chave
vai para o Git: `certs/*` está no `.gitignore`, e o CI reprova o build se achar uma.

```powershell
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out certs/private.pem
```

```powershell
openssl rsa -in certs/private.pem -pubout -out certs/public.pem
```

O `genpkey` grava em PKCS#8, o formato que o agendamento lê. Para usar um par guardado em outro
lugar, aponte `JWT_PRIVATE_KEY_FILE` e `JWT_PUBLIC_KEY_FILE` para os arquivos num `.env`
([`.env.example`](.env.example)). Sem a chave, o serviço não sobe: o agendamento sem a privada,
o histórico sem a pública.

### 2. Subir tudo

```powershell
docker compose up --build -d
```

Sobe os três serviços, construídos pelos alvos do [`Dockerfile`](Dockerfile) no perfil `local`,
os três bancos, o Kafka e a sua interface, o RabbitMQ e o Mailpit. Cada serviço responde
`"status":"UP"` em `/actuator/health` quando está pronto. O passo a passo com as verificações
esperadas está no [quickstart da F1](specs/001-autenticacao/quickstart.md).

### Portas

| Componente | Porta | Endereço |
| --- | --- | --- |
| scheduling-service | 8081 | http://localhost:8081/actuator/health |
| notification-service | 8082 | http://localhost:8082/actuator/health |
| history-service | 8083 | http://localhost:8083/actuator/health |
| Kafka (cliente) | 9092 | — |
| Kafka (interface) | 8090 | http://localhost:8090 |
| RabbitMQ (painel) | 15672 | http://localhost:15672 (guest / guest) |
| Mailpit (caixa de entrada) | 8025 | http://localhost:8025 |
| PostgreSQL agendamento | 5433 | — |
| MongoDB notificações | 27017 | — |
| PostgreSQL histórico | 5435 | — |

Para rodar um serviço fora do compose, com a infraestrutura de pé: `./mvnw -pl <serviço>
spring-boot:run -Dspring-boot.run.profiles=local` (as chaves são lidas de `certs/`).

Para mudar usuário e senha dos bancos ou do broker, copie [`.env.example`](.env.example) para
`.env`. Para mudar as portas, altere o lado esquerdo dos mapeamentos em
[`docker-compose.yml`](docker-compose.yml).

### Derrubar

```powershell
docker compose down -v
```

## 4. Usuários de demonstração

Carregados pela migração `V1` do agendamento, com as senhas em BCrypt no banco. São valores de
demonstração, sem uso fora do ambiente local
([research R14](specs/001-autenticacao/research.md#r14--carga-de-demonstração)):

| Usuário | Perfil | Senha | Cadastro vinculado |
| --- | --- | --- | --- |
| `dr.house` | DOCTOR | `Senha@Medico1` | Gregory House, Clínica médica |
| `enf.ana` | NURSE | `Senha@Enfermeira1` | Ana Lima |
| `paciente.maria` | PATIENT | `Senha@Paciente1` | Maria Souza (`patientId` `a1000000-0000-4000-8000-000000000001`) |

### Obter um token

```powershell
curl.exe -s -X POST -u dr.house:Senha@Medico1 http://localhost:8081/api/v1/auth/token
```

Resposta `200`, com `Cache-Control: no-store`:

```json
{ "token": "eyJhbGciOiJSUzI1NiJ9…", "type": "Bearer", "expiresAt": "2026-12-19T15:00:00Z" }
```

O token vale 1 hora e declara `sub` (login), `uid` (o usuário), `roles` (o perfil) e, só para o
PATIENT, `patientId`. Use-o como `Authorization: Bearer <token>` no agendamento e no histórico.
Senha errada e usuário inexistente recebem a mesma resposta: `401` em `ProblemDetail`, com
`WWW-Authenticate: Basic realm="scheduling"`.

## 5. Endpoints

### Agendamento — REST (token na Sprint 1, consultas na Sprint 2)

| Método e rota | Operação | Perfis |
| --- | --- | --- |
| `POST /api/v1/auth/token` (HTTP Basic) | obter token | todos |
| `POST /api/v1/appointments` | agendar | DOCTOR, NURSE |
| `GET /api/v1/appointments/{id}` | ler uma consulta e a sua versão | DOCTOR, NURSE |
| `PATCH /api/v1/appointments/{id}` | remarcar ou trocar o médico | DOCTOR, NURSE |
| `POST /api/v1/appointments/{id}/cancelamento` | cancelar | DOCTOR, NURSE |
| `POST /api/v1/appointments/{id}/atendimento` | registrar atendimento | DOCTOR |

Edições exigem `If-Match` com a versão (`ETag`) da consulta: versão desatualizada → 412,
cabeçalho ausente → 428. Erros em `ProblemDetail` (RFC 9457). Documentação interativa no Swagger
UI, só no perfil `local`: http://localhost:8081/swagger-ui.html.

### Histórico — GraphQL (Sprint 4)

```graphql
query {
  patientHistory(patientId: "3a7e…", period: UPCOMING, page: 0, size: 20) {
    total hasNext
    items { appointmentId scheduledAt status doctor { name specialty } reason notes }
  }
}
```

`myAppointments(period)` é a consulta do PATIENT, que usa a identificação de paciente do token.
O histórico não tem mutations: ele é alimentado pelos anúncios, com consistência eventual.

Os contratos completos — token, REST, GraphQL e eventos — estão no
[roadmap, seção Contratos](docs/roadmap.md#contratos).

### Em todos os serviços

`/actuator/health`, `/actuator/info` e `/actuator/prometheus`, abertos sem token só no perfil
`local`. Fora dele, toda rota exige token: sem ele, `401` em `ProblemDetail`.

## 6. Mensageria

O mesmo anúncio sai por dois canais ([ADR-006](docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)):

| Item | Kafka — histórico | RabbitMQ — notificações |
| --- | --- | --- |
| Destino | tópico `hospital.appointments.events`, compactado | exchange `hospital.appointments` (topic) |
| Chave / roteamento | `appointmentId` | `appointment.scheduled`, `appointment.rescheduled`, `appointment.cancelled`, `appointment.completed` |
| Consumidor | grupo `history-service` | fila `notification.appointments` |
| Mensagens mortas | `hospital.appointments.events.DLT` | `notification.appointments.dlq` |
| Onde ver | http://localhost:8090 | http://localhost:15672 |

Por que dois brokers: o histórico é uma projeção que precisa de ordem por consulta e de poder ser
reconstruída relendo o tópico; as notificações são tarefas que precisam de confirmação por
mensagem, retry e DLQ. E-mails no Mailpit (http://localhost:8025).

## 7. Decisões e interpretação das permissões

Dezessete registros em [`docs/adr/`](docs/adr/README.md), cada um com as aulas e os projetos em que se apoia. Os que definem o desenho e a entrega:

| ADR | Decisão |
| --- | --- |
| [ADR-001](docs/adr/ADR-001-separacao-em-tres-servicos.md) | Separação em três serviços, integrados só por eventos |
| [ADR-002](docs/adr/ADR-002-arquitetura-limpa-no-agendamento.md) | Arquitetura Limpa no agendamento |
| [ADR-003](docs/adr/ADR-003-camadas-no-historico.md) | Arquitetura em camadas, com GraphQL, no histórico |
| [ADR-004](docs/adr/ADR-004-camadas-no-notificacoes.md) | Camadas, sem API de negócio, nas notificações |
| [ADR-005](docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) | REST no agendamento, GraphQL somente no histórico |
| [ADR-006](docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | Kafka para o histórico, RabbitMQ para as notificações |
| [ADR-011](docs/adr/ADR-011-interpretacao-das-permissoes.md) | Interpretação das permissões do enunciado |
| [ADR-016](docs/adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md) | Toda sprint fecha com testes de unidade, de arquitetura e de integração para cada situação, nova e anterior |
| [ADR-017](docs/adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md) | Toda sprint fecha com a collection do Postman em dia e um print de cada resposta |
| [ADR-018](docs/adr/ADR-018-codigo-em-ingles.md) | Todo nome de código em inglês (pacotes, classes, tabelas, propriedades, campos e rotas do contrato, serviços); comentários, mensagens e documentação em português |

### Interpretação das permissões (importante para a avaliação)

O enunciado diz que médicos "podem visualizar e editar o histórico" e enfermeiros "podem
registrar consultas e acessar o histórico". Este projeto adota a leitura do
[ADR-011](docs/adr/ADR-011-interpretacao-das-permissoes.md):

- **Editar o histórico** = registrar o atendimento (observações clínicas e marcação de
  COMPLETED). **Exclusivo do MÉDICO.** Acontece no agendamento, dono das escritas, e chega ao
  histórico pelo anúncio `appointment.completed`.
- **Registrar e modificar consultas** = agendar, remarcar, trocar o médico e cancelar. **MÉDICO e
  NURSE.**
- **PATIENT** só visualiza, no histórico, as consultas da identificação de paciente do seu
  token — nunca de argumento enviado pelo cliente.

**Sobre o estilo das APIs.** O enunciado agrupa o serviço de agendamento sob a seção de GraphQL.
Este projeto usa GraphQL onde o enunciado pede consultas flexíveis — o histórico — e REST para os
comandos do agendamento ([ADR-005](docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md)).

## 8. Testes

```powershell
./mvnw verify
```

Roda também na integração contínua a cada push ([`ci.yml`](.github/workflows/ci.yml)), junto com
a varredura de segredos. Roda as **57 regras ArchUnit** que provam a arquitetura de cada
serviço — 30 no agendamento (`ArchitectureTest` e `InfrastructureModulesTest`), 15 no histórico e
12 nas notificações —, os testes de unidade e os de integração com Testcontainers (PostgreSQL e
MongoDB), que exigem o Docker rodando. Os testes geram um par RSA temporário: nenhuma chave fica
em `src/test`.

**Rastreabilidade** (Princípio II): cada critério de aceite tem ao menos um teste com o código do
critério no nome, no formato `F<n>_CA<m>_descricaoCurta` — por exemplo
`F3_CA6_nurseCannotRecordEncounter`. Além dos critérios, cada situação possível de cada
endpoint tem teste
([ADR-016](docs/adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)); a matriz da
Sprint 1 está no [relatório](docs/sprints/sprint-1-relatorio.md#82-matriz-de-situações).

### Collection do Postman

A pasta [`postman/`](postman/README.md) tem a collection e o ambiente para importar no Postman,
com uma requisição por situação de cada endpoint disponível, as verificações automáticas de cada
uma e um [print de cada resposta](postman/prints/index.md). Para rodar tudo pelo Newman, com o
compose de pé:

```powershell
sh postman/tools/run.sh
```

O relatório do OWASP ZAP baseline entra na Sprint 6.

## Estado por sprint

| Sprint | Objetivo | Estado |
| --- | --- | --- |
| 0 | Concepção: referências, constituição, ADRs e DAS aceitos, specs, roadmap, esqueletos com ArchUnit, infraestrutura | **concluída** (2026-12-18) |
| 1 | Segurança (F1), `Dockerfile` e serviços no compose | **concluída** (2026-12-19) |
| 2 | Agendamento REST (F2, F3) | pendente |
| 3 | Mensageria e notificações (F4), com a resiliência do envio de e-mail | pendente |
| 4 | Histórico GraphQL (F5) | pendente |
| 5 | Resiliência e observabilidade: métricas, expurgo e reprocessamento | pendente |
| 6 | Qualidade e entrega (F6) | pendente |

Relatórios: [Sprint 0](docs/sprints/sprint-0-relatorio.md) e [Sprint 1](docs/sprints/sprint-1-relatorio.md).
A Sprint 1 não pediu ADR novo: as decisões dela detalham o ADR-002, o ADR-007 e o ADR-013
([research da F1](specs/001-autenticacao/research.md#r18--decisões-que-exigiriam-adr-novo)).

## Estrutura do repositório

```text
hospital-tech-challenge/
├── pom.xml                           # pom pai com os três módulos
├── scheduling-service/              # Arquitetura Limpa: domain, application, adapter, infrastructure
├── history-service/                # camadas: controller, service, repository, entity...
├── notification-service/              # camadas: messaging, scheduler, service, repository, mail...
├── Dockerfile                        # um alvo por serviço
├── docker-compose.yml                # serviços e infraestrutura (perfil local)
├── certs/                            # par RSA gerado na máquina; fora do Git
├── postman/                          # collection, ambiente, prints e ferramentas
├── .specify/memory/constitution.md   # governança (SDD)
├── specs/                            # F1 a F6: spec.md + checklists; F1 com plano, tarefas e quickstart
└── docs/
    ├── roadmap.md                    # plano, contratos e sprints
    ├── adr/                          # ADR-001 a ADR-018
    ├── DAS/                          # documento de arquitetura: sistema e cada serviço
    ├── c4/                           # diagramas C4 (draw.io), níveis 1 a 3
    ├── arquitetura/                  # um documento por serviço
    ├── db/                           # modelo de dados por serviço
    ├── auditoria/                    # auditoria da concepção e aderência ao enunciado
    ├── referencias/                  # aulas, projetos de referência e normas
    ├── sprints/                      # relatório por sprint
    ├── sdd/                          # prompts do Spec Kit
    └── desafio/                      # enunciado da Fase 3
```

## Licença

[MIT](LICENSE).
