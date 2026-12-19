# Histórico — arquitetura em camadas, com GraphQL

[← Índice](README.md) · Decisões: [ADR-003](../adr/ADR-003-camadas-no-historico.md),
[ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md),
[ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md) ·
Specs: [F5](../../specs/005-historico-graphql/spec.md), [F1](../../specs/001-autenticacao/spec.md) (verificação do token)

## 1. O que as aulas ensinam

- **Fase 3, [GraphQL, Aula 3](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-03-introducao-ao-graphql.pdf)** (p. 5–9) — o GraphQL
  deixa o cliente escolher os campos, evitando *overfetching* (p. 8); queries leem, mutations
  escrevem; quando usar (p. 9).
- **Fase 3, [GraphQL, Aula 4](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-04-construindo-apis-com-graphql.pdf)** — o schema em
  SDL define o contrato (p. 3); resolvers devem ser leves e deixar a lógica de negócio densa para
  serviços (p. 5); DataLoader agrupa as buscas de um mesmo campo para evitar N+1 (p. 6); um único
  endpoint e paginação por argumentos (p. 8).
- **Fase 3, [Arquitetura Distribuída, Aula 1](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf)**
  — cada microsserviço é dono do seu banco (p. 17); daí a cópia de leitura alimentada por eventos.
- **Fase 3, Mensageria, [Aulas 2](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-02-introducao-ao-kafka.pdf) e
  [3](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf)** — Kafka: *consumer groups*
  (Aula 2, p. 8); ordem garantida dentro da partição e offset (Aula 3, p. 5); retomada e
  reprocessamento a partir do offset (p. 6). É o que dá ao histórico ordem por consulta e
  reconstrução ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)).
- **Fase 2, [Spring Data, Aula 6 — CAP](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf)** (p. 7–9)
  — consistência eventual: o histórico alcança o agendamento, mas não ao mesmo tempo.
- **Fase 2, [Modelagem, Aula 2](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf)** (p. 5–6) —
  desnormalização intencional para leitura (nome do paciente e do médico na cópia).
- **Fase 1, [Spring MVC, Aula 4](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-04-desenvolvimento-de-apis-restful-com-spring-mvc.pdf)**
  (p. 4) — `controller` → `service` → `repository`, aplicado no projeto de referência
  [`fase-01/camadas`](../referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/).

## 2. O que os autores dizem

- **Fowler, *Patterns of Enterprise Application Architecture***, cap. 1: as três camadas principais
  (apresentação, domínio, dados) e a regra de que cada uma só depende da de baixo; *Service Layer*
  como fronteira das operações da aplicação.
- **Fowler, "CQRS"** e **Richardson, *Microservices Patterns***, cap. 7: um modelo de leitura
  separado, atualizado por eventos, com consistência eventual.

## 3. Como o serviço implementa

```text
br.com.fiap.hospital.historico
├── controller   HistoricoGraphQlController   @QueryMapping, @BatchMapping — valida, autoriza, delega
├── service      HistoricoService             período, paginação, acesso do paciente
│                AtualizacaoHistoricoService  upsert por consulta, descarte por versão
├── repository   ConsultaHistoricoRepository, PacienteHistoricoRepository, MedicoHistoricoRepository
├── entity       ConsultaHistorico, PacienteHistorico, MedicoHistorico (@Entity)
├── dto          ConsultaHistoricoDTO, PaginaHistoricoDTO, MedicoDTO, ConsultaAnuncio
├── mapper       HistoricoMapper (entity → dto), escrito à mão
├── messaging    ConsultaAnuncioListener (@KafkaListener, grupo historico-service) — delega ao service
├── security     SecurityConfig (Resource Server, só chave pública), AcessoPaciente
├── exception    GraphQlExceptionResolver (BAD_REQUEST, FORBIDDEN, NOT_FOUND)
└── config       GraphQlConfig (scalar DateTime), KafkaConfig (tópico compactado, DLT, retry)
```

| Camada | Pacotes | Pode depender de |
| --- | --- | --- |
| Apresentação (entrada) | `controller`, `messaging` | serviço, `dto`, `security` |
| Serviço | `service`, `mapper` | persistência, `dto` |
| Persistência | `repository`, `entity` | nada acima dela |

O schema GraphQL (`schema.graphqls`) é o contrato da camada de apresentação, e o `@Controller`
do Spring for GraphQL é o ponto de entrada dela. O listener de anúncios é a segunda entrada da
mesma camada: as duas só falam com o serviço.

### Fluxo: leitura

```text
POST /graphql  { historicoPaciente(pacienteId, periodo: FUTURAS) { ... medico { nome } } }
  SecurityConfig: JWT verificado com a chave pública (F1 FR-011)
  HistoricoGraphQlController.historicoPaciente
    → HistoricoService.historico(jwt, pacienteId, periodo, pagina, tamanho)
        AcessoPaciente: PACIENTE só com o pacienteId do token (F5 FR-006, FR-007)
        ConsultaHistoricoRepository: filtro e ordem do período (F5 FR-001, FR-003)
    → HistoricoMapper → PaginaHistoricoDTO
  HistoricoGraphQlController.medico  @BatchMapping — uma consulta para todos os médicos da página
```

### Fluxo: escrita pelo anúncio

```text
hospital.consultas.eventos (Kafka, chave consultaId) → ConsultaAnuncioListener
  → AtualizacaoHistoricoService.aplicar(anuncio)   @Transactional
      versão ≤ registrada → descarta (F5 FR-012)
      upsert de PacienteHistorico, MedicoHistorico e ConsultaHistorico (F5 FR-011)
  ← offset confirmado só depois do commit (entrega pelo menos uma vez)
  exceção após 3 tentativas → hospital.consultas.eventos.DLT

Reconstrução (F5 FR-017): apagar as tabelas, voltar o offset do grupo ao início e deixar o
listener reler o tópico compactado, que guarda o último anúncio de cada consulta.
```

## 4. Padrões adotados e por quê

| Padrão | Onde | Problema que resolve |
| --- | --- | --- |
| Arquitetura em camadas | todos os pacotes | Leitura sem invariantes de domínio não precisa de portas |
| Service Layer | `service` | Regra do paciente e período fora do resolver (Aula 4, p. 5) |
| DataLoader (`@BatchMapping`) | `controller` | N+1 ao pedir o médico de cada item (F5 FR-014) |
| Modelo de leitura (CQRS leve) | `entity` + `AtualizacaoHistoricoService` | Histórico sem chamar o agendamento (F5 FR-010) |
| Consumidor idempotente | `versao` + chave por consulta | Entrega repetida e fora de ordem (ADR-010) |
| Projeção reconstruível | tópico compactado + offset | Banco do histórico refeito relendo o tópico (F5 FR-017) |
| DTO + mapper | `dto`, `mapper` | Entidade JPA nunca sai pela API |

## 5. Desvios conscientes

- **Mapper manual em vez de MapStruct** — três mapeamentos simples não pagam a geração de código.
- **GraphQL em vez de REST** — a referência expõe REST; o enunciado pede GraphQL aqui.
- **Sem mutations** — a referência tinha CRUD; aqui a escrita só chega por anúncio (F5 FR-016).
- **`ConsultaAnuncio` duplicado** do agendamento, de propósito — compartilhar um módulo de
  contratos acoplaria os deploys (Princípio IV).

## 6. Como o build verifica

`ArchitectureTest` (15 regras, já em `mvn verify`), no molde das cinco regras da referência, mais
ciclos entre pacotes, nomes por papel, o confinamento de GraphQL, Kafka, JPA e Spring Security
ao pacote que os usa, e `historico_nao_conhece_usuarios`, que proíbe as classes de usuário e de
senha do Spring Security (F1 FR-011):

1. `layeredArchitecture()`: Controller e Messaging → Service → Repository.
2. `controller` e `messaging` não dependem de `repository` nem de `entity`.
3. `entity` não depende de `dto`, `controller`, `messaging` nem `mapper`.
4. Classes de `repository` são interfaces.
5. `@Transactional` só em `service`.

Além disso: `HttpGraphQlTester` para cada critério da F5 (inclusive o que conta consultas ao banco
para o N+1), Testcontainers PostgreSQL para as consultas por período e Kafka para o listener e a reconstrução.
