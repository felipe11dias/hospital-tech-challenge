# Agendamento — Arquitetura Limpa

[← Índice](README.md) · Decisão: [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) ·
Specs: [F1](../../specs/001-autenticacao/spec.md), [F2](../../specs/002-agendar-consulta/spec.md),
[F3](../../specs/003-modificar-consulta/spec.md)

## 1. O que as aulas ensinam

Fase 2, Arquiteturas Modernas — Clean Architecture (e-books em
[`docs/referencias`](../referencias/README.md#aulas); a referência
[`postech-fase2-restaurantes-app`](../referencias/projetos/postech-fase2-restaurantes-app/docs/arquitetura/README.md)
aplica o mesmo conteúdo):

- **[Aula 1](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-01-objetivos-conceitos-e-ideias.pdf)** (p. 6–8) — a Arquitetura Limpa
  organiza o sistema em torno das regras de negócio; as dependências apontam de fora para dentro,
  e o ganho é trocar banco ou framework com impacto mínimo nas regras e testá-las isoladamente.
- **[Aula 2](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-02-entendendo-a-arquitetura.pdf)** (p. 5–11) — as quatro camadas
  (Entidades, Casos de Uso, Adaptadores de Interface, Frameworks & Drivers); controllers e
  gateways (p. 8–9); inversão de dependência (p. 9): as camadas internas declaram as interfaces de
  que precisam, e o Spring fica restrito à última.
- **[Aula 3](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-03-a-camada-entidades.pdf)** (p. 5–14) — entidades que validam o
  próprio estado; o caso de uso com fábrica `create(gateway)` e método `run(dto)`, testado com o
  gateway simulado (p. 13–14).
- **[Aula 4](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-04-clean-code-em-testes-na-pratica.pdf)** (p. 10) — Arrange, Act,
  Assert nos testes de unidade.
- **[Aula 5](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-05-paradigmas-de-programacao-e-de-componentes.pdf)** (p. 3–10) —
  Controller, Gateway e Presenter como a fronteira com o mundo exterior.
- **[Aula 6](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-06-principios-de-design.pdf)** (p. 5–10) e
  **[Aula 7](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-07-a-arquitetura.pdf)** (p. 5–8) — independência de frameworks;
  controllers orquestram, gateways traduzem, presenters formatam.

Da Fase 1: SOLID ([DIP, Aula 6](../referencias/aulas/fase-1/04-principios-do-solid/aula-06-dependency-inversion-principle.pdf)),
padrões *Factory* e *Adapter* ([OO, Aula 3](../referencias/aulas/fase-1/03-paradigma-da-orientacao-a-objetos/aula-03-design-patterns-em-oo.pdf), p. 5–12)
e REST com OpenAPI ([Spring MVC, Aulas 3](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-03-introducao-as-apis-restful.pdf) e
[5](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-05-boas-praticas-e-manutencao.pdf)).

Da Fase 3, o que entra neste serviço:
[Segurança, Aula 1](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (`UserDetailsService`
e BCrypt, p. 8–17; RBAC, p. 19–29),
[Aula 2](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-02-autenticacao-e-autorizacao.pdf) (JWT assinado com a chave privada e
verificado com a pública, p. 6–8; par de chaves com OpenSSL, p. 10) e
[Aula 3](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-03-introducao-a-criptografia.pdf) (criptografia assimétrica, p. 5–8);
[Mensageria, Aula 3](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (produtor
Kafka com chave, ordem por partição, p. 5) e [Aula 5](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf)
(publicação numa exchange *topic*, p. 8).

## 2. O que os autores dizem

- **Martin, *Clean Architecture***, cap. 22: a regra de dependência — código só aponta para
  dentro; cap. 20: casos de uso contêm as regras específicas da aplicação e recebem e devolvem
  estruturas simples; cap. 11 (DIP): quem usa a abstração a declara, por isso as portas ficam em
  `application`.
- **Cockburn, *Writing Effective Use Cases***: um caso de uso por objetivo do ator, com cenário
  principal e extensões — que aqui viram as exceções de negócio.
- **Richardson, *Microservices Patterns***, cap. 3: a caixa de saída transacional (*transactional
  outbox*) para publicar eventos sem transação distribuída.

## 3. Como o serviço implementa

```text
br.com.fiap.hospital.scheduling
├── domain           só JDK
│   ├── Guard             requireNonNull, requireNonBlank, require → InvariantViolationException
│   ├── entity/appointment Appointment, AppointmentStatus, Encounter
│   ├── entity/person     Patient, Doctor, Nurse
│   ├── entity/user       User, Role
│   ├── vo                Cpf, Crm, Coren, Email, Reason (records)
│   └── exception         DomainException e filhas (InconsistentData, ResourceNotFound,
│                         ScheduleConflict, VersionConflict), InvariantViolation
├── application      só domain
│   ├── usecase/appointment Schedule, Find, Reschedule, Cancel, RecordEncounter
│   ├── usecase/auth      LoadCredential, IssueToken
│   ├── policy/appointment ScheduleAvailabilityPolicy (RN2)
│   ├── gateway           IAppointmentGateway, IPatientGateway, IDoctorGateway, IUserGateway,
│   │                     IAnnouncementGateway, ITokenGateway, IUnitOfWork, IPasswordEncoder
│   └── dto               entradas dos casos de uso
├── adapter          application + domain
│   ├── controller        AppointmentController, AuthController
│   ├── gateway           implementações das portas (entidade ↔ *Data)
│   ├── datasource        I*DataSource + records *Data
│   ├── service           ITokenEncoder, IAnnouncementPublisher
│   └── presenter         AppointmentPresenter → *View
└── infrastructure   o único pacote com Spring
    ├── main              CompositionConfig
    ├── api/rest/spring   *RestController, request/response, ProblemDetail, security, springdoc
    ├── persistence/jpa   *JpaEntity, *DataSourceJpa, TransactionalUnitOfWork
    ├── messaging/rabbitmq RabbitConfig, AnnouncementPublisherRabbit, varredura do canal RABBITMQ
    ├── messaging/kafka   KafkaConfig, AnnouncementPublisherKafka (chave appointmentId), varredura do canal KAFKA
    ├── token/jwt         JwtTokenEncoder (Nimbus, RS256)
    └── crypto            PasswordEncoderConfig (BCrypt de custo 10, usado pela cadeia Basic)
```

### Fluxo: agendar

```text
POST /api/v1/appointments
  AppointmentRestController           infra: @PreAuthorize, validação sintática, If-Match/ETag
    → AppointmentController.schedule   adapter: monta gateways e caso de uso
      → IUnitOfWork.execute(...)
          ScheduleAppointmentUseCase.run(dto)
            Appointment.schedule(...)          domain: data futura, motivo ≤ 500
            ScheduleAvailabilityPolicy              application: RN2 pela porta
            appointmentGateway.save(...)
            announcementGateway.register(...)  evento + uma entrega por canal, mesma transação (ADR-009, ADR-006)
      ← após o commit: IAnnouncementPublisher.publishPending()   Kafka e RabbitMQ, cada um no seu canal
    → AppointmentPresenter → AppointmentResponse   201 + Location + ETag
```

### Fluxo: obter token

```text
POST /api/v1/auth/token  (HTTP Basic)
  cadeia de filtros Basic → UserDetailsService (infra)
    → ICredentialReader → AuthController.credentialOf → LoadCredentialUseCase
  AuthRestController → AuthController.issue → IssueTokenUseCase
    → ITokenGateway → TokenGateway (User → claims) → ITokenEncoder → JwtTokenEncoder
```

### Onde mora cada regra das specs

| Regra | Camada | Classe |
| --- | --- | --- |
| Data futura (F2 RN1), motivo ≤ 500, transições (F3 FR-013), observação obrigatória | domain | `Appointment`, `Encounter` |
| Agenda livre (F2 RN2) | application | `ScheduleAvailabilityPolicy` + índice único parcial no banco |
| Anúncio na mesma transação (F2 FR-010) | application + infra | `IAnnouncementGateway`, `IUnitOfWork` |
| Versão divergente (F3 FR-009) e ausente (F3 FR-015) | infra + domain | `If-Match` → `VersionConflictException` |
| Perfil por operação (F1 FR-008) | infra | `@PreAuthorize` nos `*RestController` |
| Autoria por referência (F2 FR-012, F3 FR-014) | application | o caso de uso recebe o `uid` do token como dado |

## 4. Padrões adotados e por quê

| Padrão | Onde | Problema que resolve |
| --- | --- | --- |
| Entidade com fábricas `create` / `restore` e construtor privado | `domain/entity` (`User`; as de consulta e pessoa seguem o mesmo molde) | Toda instância passa pela mesma validação; `restore` exige o id e traz a auditoria (Aula 03; padrão das entidades da referência da Fase 2) |
| Setter que revalida, e `fill` pelos setters | `User.setLogin`, `changePasswordHash`, `setRole`, `linkPerson` | A entidade continua válida depois de criada, e a regra de cada campo mora num lugar só |
| Cláusula de guarda | `Guard` → `InvariantViolationException` | A validação lê como uma frase e sempre lança o mesmo tipo, distinguível de uma `IllegalArgumentException` de biblioteca |
| Enum com `from(String)` | `Role` | Valor desconhecido vira erro de domínio, não `IllegalArgumentException` do `valueOf` |
| Caso de uso por intenção | `application/usecase` | A regra de cada ação num lugar só, testável sem Spring |
| Porta e adaptador (gateway) | `application/gateway` ↔ `adapter/gateway` | O caso de uso não conhece JPA, AMQP nem JWT |
| Unidade de trabalho | `IUnitOfWork` | Transação sem `@Transactional` no núcleo |
| Presenter | `adapter/presenter` | O formato de saída não vaza para o caso de uso |
| Raiz de composição | `CompositionConfig` | Um único ponto conhece todas as implementações |
| Caixa de saída por canal | `published_event` + `event_delivery` + uma varredura por canal | Anúncio nunca perdido, nunca de fato não gravado, e um broker fora do ar não segura o outro ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)) |
| Controle otimista | `version` + `ETag`/`If-Match` | Edição concorrente não sobrescreve em silêncio |

## 5. Desvios conscientes

- **`ETag`/`If-Match` em vez de versão no corpo** — a referência não tinha edição concorrente
  exposta; aqui o HTTP já padroniza o mecanismo ([ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md)).
- **Publicação pedida pelo adapter, depois do commit** — a referência não publicava eventos. A
  chamada fica fora do caso de uso para que ele não dependa de "depois do commit", que é detalhe
  da infraestrutura.
- **Sem recuperação de senha nem e-mail** neste serviço — o e-mail é responsabilidade do
  `notification-service`, por anúncio.
- **Entidades no molde da referência, com três ajustes.** Os instantes de auditoria são `Instant`,
  não `LocalDateTime`, porque as colunas são `timestamptz` e o serviço já trabalha com `Instant`
  (JWT, `Clock`). O perfil é o enum `Role` sem o prefixo `ROLE_` ([ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md),
  [ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md)), e não o `RoleName`
  da referência. E a `AuditableJpaEntity` só lê as colunas na F1, porque o usuário nasce pela carga
  inicial; o `AuditingEntityListener` entra com a primeira escrita, na Sprint 2.
- **Nomes em inglês** no código, como na referência ([ADR-018](../adr/ADR-018-codigo-em-ingles.md)).

## 6. Como o build verifica

As regras abaixo já rodam em `mvn verify` (30 no total: 15 em cada classe), em
`scheduling-service/src/test/java/br/com/fiap/hospital/scheduling/architecture`. Usam
`allowEmptyShould(true)` para valer desde o pacote vazio, como na referência da Fase 2.

- `ArchitectureTest` — `onionArchitecture()`: `domain` não depende de nada do projeto;
  `application` só de `domain`; `adapter` nunca de `infrastructure`; Spring, JPA, AMQP, Security e
  Nimbus só em `infrastructure`.
- `InfrastructureModulesTest` — sem ciclos entre pacotes; cada biblioteca só no seu módulo;
  sufixos `UseCase`, `Gateway`, `JpaEntity`, `RestController`; nenhum `@Component` em `adapter`;
  `@PreAuthorize` só em `*RestController` e `UserDetailsService` só na segurança da API (F1).
- A matriz de permissões já é provada como regra, antes dos endpoints: `PermissionsTest` chama um
  alvo anotado com as constantes de `Permissions` com cada perfil (F1 CA11 a CA13).
- Testes de unidade de entidades e casos de uso com JUnit, Mockito e AssertJ, sem contexto Spring.
- MockMvc com `jwt()` para a matriz de permissões e os códigos HTTP; Testcontainers PostgreSQL, Kafka e
  RabbitMQ para persistência e caixa de saída.
