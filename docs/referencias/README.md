# Referências do projeto

Tudo o que fundamenta as decisões do projeto, guardado no projeto (os e-books, só na cópia local): as aulas da
Pós-Tech FIAP (Arquitetura e Desenvolvimento em Java) de cada fase, os projetos de referência do
GitHub e as normas citadas nos contratos. Cada item diz **onde o projeto o usa**; os documentos
de arquitetura citam as aulas por fase, aula e página, sempre resumindo, nunca transcrevendo.

| Pasta | Conteúdo |
| --- | --- |
| [`aulas/`](aulas/) | 63 e-books das Fases 1, 2 e 3, um por aula, organizados por fase e disciplina |
| [`projetos/`](projetos/) | 4 projetos de referência, copiados do GitHub sem o histórico do Git |
| [`normas/`](normas/) | 6 RFCs que definem os contratos HTTP e do token |

> **Uso.** As aulas são material do curso, licenciadas para o aluno, e cada PDF traz uma marca
> d'água com os dados pessoais de quem o baixou. Por isso ficam só na máquina local:
> `aulas/` está no `.gitignore`, e quem clona o repositório baixa os e-books no portal (ver a
> [auditoria da concepção](../auditoria/auditoria-da-concepcao.md#51-e-books-com-dado-pessoal-num-repositório-público)). As videoaulas
> também ficam no portal.

## Aulas

### Fase 1 — Spring Explorer

**Fundamentos de Desenvolvimento em Java (capítulo do projeto)**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Capítulo do projeto — Fase 1 | [PDF](aulas/fase-1/00-fundamentos-de-desenvolvimento-em-java/capitulo-do-projeto.pdf) | p. 3–4 | Molde do Tech Challenge: backend Spring Boot, Docker Compose, collection e documentação — [F6](../../specs/006-operabilidade/spec.md) |

**Containers e Dockerização**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Introdução ao Docker | [PDF](aulas/fase-1/01-containers-e-dockerizacao/aula-01-introducao-ao-docker.pdf) | p. 9–10 | Dockerfile *multistage* de cada serviço (Sprint 1) — [F6](../../specs/006-operabilidade/spec.md) |
| Aula 2 — Gerenciamento de Contêineres | [PDF](aulas/fase-1/01-containers-e-dockerizacao/aula-02-gerenciamento-de-conteineres.pdf) | — | Base de operação dos contêineres |
| Aula 3 — Orquestração de Contêineres (Docker Compose) | [PDF](aulas/fase-1/01-containers-e-dockerizacao/aula-03-orquestracao-de-conteineres-docker-compose.pdf) | p. 5–7 | Redes e volumes do [`docker-compose.yml`](../../docker-compose.yml) — [F6](../../specs/006-operabilidade/spec.md) |
| Aula 4 — Melhores Práticas e Solução de Problemas | [PDF](aulas/fase-1/01-containers-e-dockerizacao/aula-04-melhores-praticas-e-solucao-de-problemas.pdf) | p. 5–6 | Camadas de imagem e boas práticas do Dockerfile |
| Aula 5 — Segurança de Contêineres | [PDF](aulas/fase-1/01-containers-e-dockerizacao/aula-05-seguranca-de-conteineres.pdf) | p. 5–9 | Varredura de imagem com Trivy — [F6](../../specs/006-operabilidade/spec.md) FR-011 |

**Spring MVC — APIs RESTful**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Introdução ao Spring MVC | [PDF](aulas/fase-1/02-spring-mvc-apis-restful/aula-01-introducao-ao-spring-mvc.pdf) | — | Base do Spring MVC |
| Aula 2 — Criação e Configuração de um Projeto Spring MVC | [PDF](aulas/fase-1/02-spring-mvc-apis-restful/aula-02-criacao-e-configuracao-de-um-projeto-spring-mvc.pdf) | p. 5–6, 12 | Injeção por construtor e anotações de controller |
| Aula 3 — Introdução às APIs RESTful | [PDF](aulas/fase-1/02-spring-mvc-apis-restful/aula-03-introducao-as-apis-restful.pdf) | p. 6–10 | Recursos, métodos e códigos HTTP do contrato REST — [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md), [F2](../../specs/002-agendar-consulta/spec.md), [F3](../../specs/003-modificar-consulta/spec.md) |
| Aula 4 — Desenvolvimento de APIs RESTful com Spring MVC | [PDF](aulas/fase-1/02-spring-mvc-apis-restful/aula-04-desenvolvimento-de-apis-restful-com-spring-mvc.pdf) | p. 4 | `@RestController` → `@Service` → `@Repository`, `@Valid`, `@ExceptionHandler` — camadas do [ADR-003](../adr/ADR-003-camadas-no-historico.md) e [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md) |
| Aula 5 — Boas Práticas e Manutenção | [PDF](aulas/fase-1/02-spring-mvc-apis-restful/aula-05-boas-praticas-e-manutencao.pdf) | p. 4–8 | OpenAPI (springdoc) e versionamento `/api/v1` — [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) |

**Paradigma da Orientação a Objetos**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Orientação a Objetos | [PDF](aulas/fase-1/03-paradigma-da-orientacao-a-objetos/aula-01-orientacao-a-objetos.pdf) | — | Base de orientação a objetos |
| Aula 2 — Exceções e Manipulação de Erros | [PDF](aulas/fase-1/03-paradigma-da-orientacao-a-objetos/aula-02-excecoes-e-manipulacao-de-erros.pdf) | p. 10–13 | Exceções de negócio como `RuntimeException` — [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |
| Aula 3 — Design Patterns em OO | [PDF](aulas/fase-1/03-paradigma-da-orientacao-a-objetos/aula-03-design-patterns-em-oo.pdf) | p. 5–12 | *Factory* (`create(...)` dos casos de uso) e *Adapter* (gateways) — [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |

**Princípios do SOLID**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Introdução aos Princípios SOLID | [PDF](aulas/fase-1/04-principios-do-solid/aula-01-introducao-aos-principios-solid.pdf) | — | Visão geral do SOLID |
| Aula 2 — Single Responsibility Principle | [PDF](aulas/fase-1/04-principios-do-solid/aula-02-single-responsibility-principle.pdf) | p. 3–4 | Um caso de uso por intenção; um serviço por responsabilidade — [ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md), [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |
| Aula 3 — Open Closed Principle | [PDF](aulas/fase-1/04-principios-do-solid/aula-03-open-closed-principle.pdf) | — | Base |
| Aula 4 — Liskov Substitution Principle | [PDF](aulas/fase-1/04-principios-do-solid/aula-04-liskov-substitution-principle.pdf) | — | Base |
| Aula 5 — Interface Segregation Principle | [PDF](aulas/fase-1/04-principios-do-solid/aula-05-interface-segregation-principle.pdf) | — | Portas pequenas, uma por necessidade do caso de uso — [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |
| Aula 6 — Dependency Inversion Principle | [PDF](aulas/fase-1/04-principios-do-solid/aula-06-dependency-inversion-principle.pdf) | — | Portas declaradas em `application`, implementadas fora — [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |

### Fase 2 — Data Guardian

**Desenvolvimento Avançado e Arquitetura de Aplicações (capítulo do projeto)**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Capítulo do projeto — Fase 2 | [PDF](aulas/fase-2/00-desenvolvimento-avancado-e-arquitetura-de-aplicacoes/capitulo-do-projeto.pdf) | p. 2–3 | Escopo da Fase 2: modelagem, Spring Data, testes, Clean Architecture |

**Modelagem de Banco de Dados**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Fundamentos de Modelagem de Dados | [PDF](aulas/fase-2/01-modelagem-de-banco-de-dados/aula-01-fundamentos-de-modelagem-de-dados.pdf) | — | Base de modelagem |
| Aula 2 — Modelagem Relacional | [PDF](aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf) | p. 5–6, 23 | Normalização no agendamento, desnormalização consciente no histórico, integridade referencial — [`docs/db`](../db/README.md), [ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md) |
| Aula 3 — Índice, Procedures, Functions e Views | [PDF](aulas/fase-2/01-modelagem-de-banco-de-dados/aula-03-indice-procedures-functions-e-views.pdf) | — | Índices: `(paciente_id, data_hora)`, índice único parcial da RN2 — [`docs/db`](../db/README.md) |
| Aula 4 — Modelagem para NoSQL | [PDF](aulas/fase-2/01-modelagem-de-banco-de-dados/aula-04-modelagem-para-nosql.pdf) | p. 4–7 | Modelo de documentos e agregação no MongoDB das notificações — [ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) |
| Aula 5 — Introdução a Banco de Dados em Grafos | [PDF](aulas/fase-2/01-modelagem-de-banco-de-dados/aula-05-introducao-a-banco-de-dados-em-grafos.pdf) | — | Não adotado: nenhum dado do domínio é um grafo |

**Spring Data JPA, SQL e NoSQL**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Introdução ao Spring Data JPA | [PDF](aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-01-introducao-ao-spring-data-jpa.pdf) | p. 5–11 | Repositórios Spring Data JPA, `@Entity`, `@Query` — histórico e `persistence/jpa` do agendamento |
| Aula 2 — Configurando o Ambiente com MySQL | [PDF](aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-02-configurando-o-ambiente-com-mysql.pdf) | — | Base (o projeto usa PostgreSQL, não MySQL) |
| Aula 3 — Integração com SQL — MySQL | [PDF](aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-03-integracao-com-sql-mysql.pdf) | p. 4, 10 | Transações: `@Transactional` no histórico e `IUnitOfWork` no agendamento — [ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) |
| Aula 4 — Integração com NoSQL — MongoDB | [PDF](aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf) | p. 8–15 | `MongoRepository`, `@Document` e índices nas notificações — [ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) |
| Aula 5 — Integração com NoSQL — Cassandra | [PDF](aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-05-integracao-com-nosql-cassandra.pdf) | — | Não adotado: Cassandra foi alternativa recusada para o histórico — [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) |
| Aula 6 — Introdução ao Teorema CAP | [PDF](aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf) | p. 7–9 | Consistência eventual entre serviços — [ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md), [F5](../../specs/005-historico-graphql/spec.md) |

**Testes Unitários e de Integração**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Introdução aos Testes no Desenvolvimento de Software | [PDF](aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-01-introducao-aos-testes-no-desenvolvimento-de-software.pdf) | — | Base de testes |
| Aula 2 — Práticas de Test Driven Development (TDD) | [PDF](aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-02-praticas-de-test-driven-development-tdd.pdf) | — | Critério de aceite vira teste com o código do critério no nome — specs F1 a F6 |
| Aula 3 — Testes Unitários com JUnit | [PDF](aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-03-testes-unitarios-com-junit.pdf) | p. 4–7 | Mockito nos testes de casos de uso, sem Spring |
| Aula 4 — Testes de Integração | [PDF](aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-04-testes-de-integracao.pdf) | p. 4–11 | Testes de integração da API (o projeto usa MockMvc e Testcontainers) |
| Aula 5 — Testes End-to-End (E2E) | [PDF](aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-05-testes-end-to-end-e2e.pdf) | — | Ponta a ponta pela collection Postman/Newman — [F6](../../specs/006-operabilidade/spec.md) |

**Arquiteturas Modernas: Clean Architecture**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Objetivos, Conceitos e Ideias | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-01-objetivos-conceitos-e-ideias.pdf) | p. 6–8 | Motivação da Arquitetura Limpa — [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |
| Aula 2 — Entendendo a Arquitetura | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-02-entendendo-a-arquitetura.pdf) | p. 5–11 | Quatro camadas, controllers instanciam gateways (p. 8–9), inversão de dependência (p. 9) — [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |
| Aula 3 — A Camada Entidades | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-03-a-camada-entidades.pdf) | p. 5–14 | Entidades com validação própria; casos de uso testados com gateway simulado — `domain`, `application` |
| Aula 4 — Clean Code em Testes na Prática | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-04-clean-code-em-testes-na-pratica.pdf) | p. 10 | Arrange, Act, Assert nos testes de unidade |
| Aula 5 — Paradigmas de Programação e de Componentes | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-05-paradigmas-de-programacao-e-de-componentes.pdf) | p. 6, 8–10 | Camada Gateway (p. 8–10); casos de uso acionados por eventos (p. 6) |
| Aula 6 — Princípios de Design | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-06-principios-de-design.pdf) | p. 5–10 | Princípios de design e independência de frameworks — regras ArchUnit do [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) |
| Aula 7 — A Arquitetura | [PDF](aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-07-a-arquitetura.pdf) | p. 5–8 | Revisão: controllers orquestram, gateways traduzem, presenters formatam |

### Fase 3 — Architect Hero

**APIs e Interfaces de Comunicação (capítulo do projeto)**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Capítulo do projeto — Fase 3 | [PDF](aulas/fase-3/00-apis-e-interfaces-de-comunicacao/capitulo-do-projeto.pdf) | p. 2–3 | Escopo da Fase 3: segurança, gRPC e GraphQL, arquitetura distribuída, mensageria |

**Segurança em Aplicações Java**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Fundamentos de Segurança em Aplicações | [PDF](aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) | p. 8–17, 19–29 | `UserDetailsService` (p. 8–9), `BCryptPasswordEncoder` (p. 12–17), RBAC com entidade de papéis (p. 19–29) — [F1](../../specs/001-autenticacao/spec.md), [ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) |
| Aula 2 — Autenticação e Autorização | [PDF](aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-02-autenticacao-e-autorizacao.pdf) | p. 5–10 | JWT assinado com chave privada e verificado com a pública (p. 6–8), *stateless* (p. 10), par RSA com OpenSSL (p. 10) — [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) |
| Aula 3 — Introdução à Criptografia | [PDF](aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-03-introducao-a-criptografia.pdf) | p. 5–8 | Criptografia assimétrica RSA — [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md) |
| Aula 4 — Configurando Spring Security | [PDF](aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-04-configurando-spring-security.pdf) | p. 5–8 | Não adotado: API Gateway (Kong) e mTLS — o sistema expõe só dois serviços ao cliente |
| Aula 5 — Teste de Segurança e Hardening | [PDF](aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-05-teste-de-seguranca-e-hardening.pdf) | p. 5–8 | Testes automatizados de autorização, OWASP Top 10 (p. 7), OWASP ZAP (p. 6–7) — [F6](../../specs/006-operabilidade/spec.md), [F1](../../specs/001-autenticacao/spec.md) |

**Construindo Aplicações com gRPC e GraphQL**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Introdução ao gRPC | [PDF](aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-01-introducao-ao-grpc.pdf) | — | Não adotado: gRPC — [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) |
| Aula 2 — Construindo APIs com gRPC | [PDF](aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-02-construindo-apis-com-grpc.pdf) | — | Não adotado: gRPC — [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) |
| Aula 3 — Introdução ao GraphQL | [PDF](aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-03-introducao-ao-graphql.pdf) | p. 5–9 | Queries aninhadas, sem *overfetching* (p. 8) — [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md), [F5](../../specs/005-historico-graphql/spec.md) |
| Aula 4 — Construindo APIs com GraphQL | [PDF](aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-04-construindo-apis-com-graphql.pdf) | p. 5–6, 8 | Resolvers leves (p. 5) e DataLoader contra o N+1 (p. 6) — [F5](../../specs/005-historico-graphql/spec.md) FR-014 |

**Arquitetura de Sistemas Distribuídos e Resiliência**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Conceitos Básicos de Arquitetura Distribuída | [PDF](aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf) | p. 16–20 | Eventos e baixo acoplamento (p. 16), microsserviço com banco próprio (p. 17), circuit breaker, retry e bulkhead (p. 19) — [ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md), [ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) |
| Aula 2 — Padrões de Resiliência | [PDF](aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-02-padroes-de-resiliencia.pdf) | p. 7–12 | Circuit breaker (p. 7), timeout (p. 10), combinação de padrões (p. 12) — [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md), [F4](../../specs/004-notificacao/spec.md) |
| Aula 3 — Implementação de Resiliência em Java | [PDF](aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-03-implementacao-de-resiliencia-em-java.pdf) | p. 6–13 | Resilience4j com janela deslizante (p. 8) — envio de e-mail, [F4](../../specs/004-notificacao/spec.md) |
| Aula 4 — Monitoramento e Escalabilidade | [PDF](aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-04-monitoramento-e-escalabilidade.pdf) | p. 8–12 | Métricas centralizadas e Prometheus (p. 8, 12), escala horizontal (p. 11) — [F6](../../specs/006-operabilidade/spec.md) |

**Comunicação Assíncrona com Kafka e RabbitMQ**

| Aula | E-book | Páginas | Onde o projeto usa |
| --- | --- | --- | --- |
| Aula 1 — Fundamentos de Mensageria | [PDF](aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf) | p. 5–9 | Mensageria, persistência e fila como *buffer* — [ADR-001](../adr/ADR-001-separacao-em-tres-servicos.md), [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) |
| Aula 2 — Introdução ao Kafka | [PDF](aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-02-introducao-ao-kafka.pdf) | p. 5–8 | Kafka, tópicos e *consumer groups* (p. 8) — [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md), [F5](../../specs/005-historico-graphql/spec.md) |
| Aula 3 — Produzindo e Consumindo Mensagens com Kafka | [PDF](aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) | p. 5–8 | Partições e ordem (p. 5), offset e retomada (p. 6), KRaft (p. 6–7) — [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md), [F5](../../specs/005-historico-graphql/spec.md) FR-017 |
| Aula 4 — Introdução ao RabbitMQ | [PDF](aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-04-introducao-ao-rabbitmq.pdf) | p. 5–8 | RabbitMQ, exchanges e filas duráveis (p. 7) — [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md), [F4](../../specs/004-notificacao/spec.md) |
| Aula 5 — Implementação Prática com RabbitMQ | [PDF](aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) | p. 5–9 | Exchange *topic* (p. 8), ack e rejeição (p. 8), DLQ (p. 9) — [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md), [F4](../../specs/004-notificacao/spec.md) |

## Projetos de referência

Cópias dos repositórios públicos do autor, no commit indicado. Para atualizar, clone de novo e
copie sem a pasta `.git` (`git archive HEAD | tar -x`), registrando o novo commit aqui.

| Projeto | Commit | O que é | Onde o projeto usa |
| --- | --- | --- | --- |
| [`postech-restaurantes-app`](projetos/postech-restaurantes-app/) · [GitHub](https://github.com/felipe11dias/postech-restaurantes-app) | `0e19044` (29/08/2026) | Tech Challenge da Fase 1, em duas versões: `fase-01/camadas` (controller → service → repository, com cinco regras ArchUnit) e `fase-01/hexagonal`, com relatórios. | Molde das camadas do histórico ([ADR-003](../adr/ADR-003-camadas-no-historico.md)) e das notificações ([ADR-004](../adr/ADR-004-camadas-no-notificacoes.md)); regras ArchUnit de camadas. |
| [`postech-fase2-restaurantes-app`](projetos/postech-fase2-restaurantes-app/) · [GitHub](https://github.com/felipe11dias/postech-fase2-restaurantes-app) | `fc8fb09` (02/11/2026) | Tech Challenge da Fase 2 em Arquitetura Limpa: `domain`, `application`, `adapter`, `infrastructure`, documentação por camada em `docs/arquitetura`, regras ArchUnit, collection com prints. | Molde do agendamento ([ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md)); formato de [`docs/arquitetura`](../arquitetura/README.md); `CompositionConfig`, `IUnitOfWork`, presenters. |
| [`spring-security-7`](projetos/spring-security-7/) · [GitHub](https://github.com/felipe11dias/spring-security-7) | `b47bd96` (02/05/2026) | Curso prático de Spring Security sobre Spring Boot 4: Basic, `UserDetailsService`, BCrypt, papéis e permissões, `@PreAuthorize`, eventos de autenticação, JWT como *resource server*. | Configuração de segurança da [F1](../../specs/001-autenticacao/spec.md) e do [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md), na geração 4 do Spring. |
| [`library-spring-boot-4`](projetos/library-spring-boot-4/) · [GitHub](https://github.com/felipe11dias/library-spring-boot-4) | `8b5b505` (25/03/2026) | Projeto mínimo em Spring Boot 4. | Conferência dos *starters* renomeados da geração 4 — [ADR-012](../adr/ADR-012-spring-boot-4-2.md). |

## Normas

| Arquivo | Norma | Onde o projeto usa |
| --- | --- | --- |
| [`rfc9110.txt`](normas/rfc9110.txt) | RFC 9110 — HTTP Semantics | Métodos, `ETag`, `If-Match` e 412 — contrato REST da F3 |
| [`rfc6585.txt`](normas/rfc6585.txt) | RFC 6585 — Additional HTTP Status Codes | 428 *Precondition Required* (F3 FR-015) |
| [`rfc9457.txt`](normas/rfc9457.txt) | RFC 9457 — Problem Details for HTTP APIs | Corpo de erro `ProblemDetail` do agendamento |
| [`rfc7519.txt`](normas/rfc7519.txt) | RFC 7519 — JSON Web Token | Claims do token (F1, ADR-007) |
| [`rfc7515.txt`](normas/rfc7515.txt) | RFC 7515 — JSON Web Signature | Assinatura do token |
| [`rfc7518.txt`](normas/rfc7518.txt) | RFC 7518 — JSON Web Algorithms | Algoritmo RS256 |

## Livros

Citados por capítulo nos ADRs e em [`docs/arquitetura`](../arquitetura/README.md). Não estão no
repositório: são obras protegidas, disponíveis em bibliotecas e livrarias.

| Autor | Obra | O que fundamenta | Onde |
| --- | --- | --- | --- |
| Robert C. Martin | *Clean Architecture* (2017) | regra de dependência (cap. 22), casos de uso (cap. 20), DIP (cap. 11) | ADR-002 |
| Alistair Cockburn | *Writing Effective Use Cases* (2000) | um caso de uso por objetivo do ator | ADR-002 |
| Martin Fowler | *Patterns of Enterprise Application Architecture* (2002) | camadas e *Service Layer* | ADR-003, ADR-004 |
| Chris Richardson | *Microservices Patterns* (2018) | banco por serviço, caixa de saída transacional (cap. 3), CQRS (cap. 7) | ADR-001, ADR-008, ADR-009 |
| Gregor Hohpe e Bobby Woolf | *Enterprise Integration Patterns* (2003) | *Idempotent Receiver*, *Dead Letter Channel*, *Guaranteed Delivery* | ADR-006, ADR-010 |
| Michael Nygard | *Release It!* (2.ª ed., 2018) | circuit breaker, bulkhead, timeouts | ADR-004 |
| Martin Kleppmann | *Designing Data-Intensive Applications* (2017) | logs particionados, ordem por chave, compactação | ADR-006 |

## O enunciado

O enunciado do Tech Challenge da Fase 3 está em [`docs/desafio/`](../desafio/), e a rastreabilidade
de cada item dele até os requisitos está no [roadmap](../roadmap.md#o-que-o-desafio-pede).
