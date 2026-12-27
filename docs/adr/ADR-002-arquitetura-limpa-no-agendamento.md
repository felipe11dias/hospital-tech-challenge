# ADR-002 — Arquitetura Limpa no serviço de agendamento

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O agendamento, que concentra as regras de negócio, usa Arquitetura Limpa em quatro anéis, com o Spring só na infraestrutura; 28 regras ArchUnit provam isso em build.

## Contexto

O agendamento concentra todas as regras de negócio do sistema: data futura, conflito de agenda
do médico, transições de status, exclusividade do médico no atendimento, controle de versão,
autoria por referência e a garantia de que cada fato vira exatamente um anúncio. É também o
serviço com mais detalhes técnicos ao redor dessas regras: REST, JPA, Flyway, Spring Security,
JWT, Kafka e RabbitMQ.

Regra misturada com detalhe técnico é o que a Fase 2 do curso ensinou a evitar. O projeto de
referência da fase anterior,
[postech-fase2-restaurantes-app](https://github.com/felipe11dias/postech-fase2-restaurantes-app),
aplicou a Arquitetura Limpa (Martin, *Clean Architecture*, cap. 22) com regras verificadas por
ArchUnit e é a base direta desta decisão.

## Decisão

O `agendamento-service` é construído em **Arquitetura Limpa**, com as quatro camadas da
referência e a regra de dependência verificada em build:

```
br.com.fiap.hospital.agendamento
├── domain          → só JDK. Entidades, objetos de valor e exceções de negócio.
│   ├── entity/consulta   Consulta, StatusConsulta, Atendimento
│   ├── entity/pessoa     Paciente, Medico, Enfermeiro
│   ├── entity/usuario    Usuario, Perfil
│   ├── vo                Cpf, Crm, Coren, Email, Motivo …  (records)
│   └── exception         RegraDeNegocioException, RecursoNaoEncontradoException,
│                         ConflitoDeAgendaException, ConflitoDeVersaoException, Guard
├── application     → só domain. Casos de uso, portas e DTOs de entrada.
│   ├── usecase/consulta  AgendarConsultaUseCase, RemarcarConsultaUseCase,
│   │                     CancelarConsultaUseCase, RegistrarAtendimentoUseCase,
│   │                     BuscarConsultaUseCase
│   ├── usecase/auth      CarregarCredencialUseCase, EmitirTokenUseCase
│   ├── policy/consulta   AgendaLivrePolicy (RN2, usada por agendar e remarcar)
│   ├── gateway           IConsultaGateway, IPacienteGateway, IMedicoGateway,
│   │                     IUsuarioGateway, IAnuncioGateway (caixa de saída),
│   │                     ITokenGateway, IUnitOfWork, IPasswordEncoder
│   └── dto               AgendarConsultaDTO, RemarcarConsultaDTO …
├── adapter         → application + domain. Nunca infrastructure.
│   ├── controller        ConsultaController, AuthController (os "maestros")
│   ├── gateway           implementações das portas; traduzem entidade ↔ *Data
│   ├── datasource        IConsultaDataSource … + records *Data
│   ├── service           ITokenEncoder, IAnuncioPublisher + records *Data
│   └── presenter         ConsultaPresenter → records *View
└── infrastructure  → qualquer camada. ÚNICO pacote com Spring, JPA, AMQP, Security.
    ├── main              CompositionConfig (raiz de composição)
    ├── api/rest/spring   controller (*RestController), dto/request, dto/response,
    │                     exception (ProblemDetail), security, route (ApiRoutes), doc
    ├── persistence/jpa   *JpaEntity, *DataSourceJpa, TransactionalUnitOfWork
    ├── messaging/rabbitmq RabbitConfig, AnuncioPublisherRabbit, varredura do canal RABBITMQ
    ├── messaging/kafka   KafkaConfig, AnuncioPublisherKafka (chave consultaId), varredura do canal KAFKA
    ├── token/jwt         JwtTokenEncoder (Nimbus, RS256)
    └── crypto            BCryptPasswordEncoder
```

Fluxo de uma escrita (agendar):

```
POST /api/v1/consultas
  ConsultaRestController (infra, @PreAuthorize, Bean Validation sintática)
    → ConsultaController.agendar (adapter) — cria gateways e caso de uso
      → IUnitOfWork.execute(() → AgendarConsultaUseCase.run(dto))
          Consulta.agendar(...)            domain: invariantes (data futura, motivo)
          AgendaLivrePolicy                application: RN2 contra o gateway
          consultaGateway.salvar(consulta)
          anuncioGateway.registrar(ConsultaAgendada)   mesma transação (ADR-009)
      ← depois do commit: IAnuncioPublisher.publicarPendentes()   caminho rápido
    → ConsultaPresenter.toView → ConsultaResponse (201 + Location + ETag)
```

Pontos fixados por esta decisão, todos herdados da referência:

- **Duas fronteiras de mapeamento.** `*JpaEntity` ≠ entidade de domínio; `*Request`/`*Response`
  ≠ DTO do caso de uso. Nenhuma anotação de framework atravessa para dentro.
- **Transação pela porta `IUnitOfWork`**, implementada com `TransactionTemplate` na
  infraestrutura — nunca `@Transactional` em caso de uso.
- **Autorização na borda de entrega**: `@PreAuthorize` nos `*RestController` da infraestrutura.
  O domínio não sabe o que é perfil de acesso; o caso de uso recebe o autor como dado.
- **Composição num ponto só**: controllers e gateways do `adapter` são objetos comuns criados em
  `infrastructure/main/CompositionConfig`, nunca `@Component`.
- **ArchUnit**: `ArchitectureTest` (regra de dependência pelo DSL `onionArchitecture`, bibliotecas
  só em `infrastructure`) e `InfrastructureModulesTest` (nenhum ciclo entre pacotes, cada
  biblioteca só no seu módulo, sufixos `UseCase`, `Gateway`, `JpaEntity`, `RestController`).

## Alternativas consideradas

**Camadas tradicionais (`controller` → `service` → `repository`)**, como no histórico. Recusada
para este serviço: aqui as regras são o produto, e em camadas tradicionais o `service` depende
de `Pageable`, `@Transactional` e da entidade JPA — a regra fica refém do framework e só é
testável com contexto Spring.

**Hexagonal (Ports & Adapters)**, a variante comparativa da Fase 1. Equivalente em intenção;
recusada por consistência: a Fase 2 consolidou o vocabulário da Arquitetura Limpa (use case,
gateway, presenter, data source), e reaproveitar a referência inteira, com as regras ArchUnit já
provadas, vale mais que trocar de vocabulário.

## Consequências

- As regras de F2 e F3 ficam testáveis com JUnit puro, sem Spring e sem banco: a pirâmide de
  testes ganha a base larga que a constituição pede.
- Custa mais classes por funcionalidade (request, DTO, entidade, data, JPA entity, view,
  response) — custo aceito e registrado, como na referência.
- A caixa de saída (ADR-009) e o token (ADR-007) passam a ser portas da aplicação, e não
  detalhes do Spring: o caso de uso registra o anúncio sem saber que existem brokers (ADR-006).
- O documento [`docs/arquitetura/agendamento-arquitetura-limpa.md`](../arquitetura/agendamento-arquitetura-limpa.md)
  descreve cada camada; qualquer desvio entra nele e no `package-info.java` da camada.

## Referências

- Fase 2, Clean Architecture: [Aula 1](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-01-objetivos-conceitos-e-ideias.pdf) (p. 6–8), [Aula 2](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-02-entendendo-a-arquitetura.pdf) (p. 5–11: camadas; p. 8–9: controllers e gateways; p. 9: inversão de dependência), [Aula 3](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-03-a-camada-entidades.pdf) (p. 5–14: entidades e casos de uso), [Aula 5](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-05-paradigmas-de-programacao-e-de-componentes.pdf) (p. 8–10: gateway), [Aula 6](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-06-principios-de-design.pdf) (p. 5–10), [Aula 7](../referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-07-a-arquitetura.pdf) (p. 5–8).
- Fase 1: [SOLID, Aula 6 — DIP](../referencias/aulas/fase-1/04-principios-do-solid/aula-06-dependency-inversion-principle.pdf); [OO, Aula 3 — Design Patterns](../referencias/aulas/fase-1/03-paradigma-da-orientacao-a-objetos/aula-03-design-patterns-em-oo.pdf) (p. 5–12: Factory e Adapter); [OO, Aula 2 — Exceções](../referencias/aulas/fase-1/03-paradigma-da-orientacao-a-objetos/aula-02-excecoes-e-manipulacao-de-erros.pdf) (p. 10–13).
- Projeto de referência: [`postech-fase2-restaurantes-app`](../referencias/projetos/postech-fase2-restaurantes-app/docs/arquitetura/README.md).
- Martin, *Clean Architecture*, cap. 11, 20 e 22; Cockburn, *Writing Effective Use Cases*.
