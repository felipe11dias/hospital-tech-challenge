<!--
SYNC IMPACT REPORT — material de revisão humana

VERSÃO 3.0.0 (2026-12-19) — CÓDIGO EM INGLÊS
Tipo de bump: MAJOR — redefine a regra de nomes do Princípio VI, que mandava os nomes do domínio
em português; o código escrito na regra anterior deixa de estar conforme.
Motivo: o código misturava os dois idiomas dentro de um mesmo nome (`IUsuarioDataSource`,
`UsuarioJpaRepository`), e o mesmo valia para o banco, a configuração e o contrato (ADR-018).
Redefinido:
- VI. Todo nome que o código define fica em inglês (pacotes, classes, métodos, variáveis,
  testes, tabelas, colunas, propriedades, campos e rotas do contrato, serviços), pelo glossário
  do ADR-018; texto para pessoas (comentários, Javadoc, logs, mensagens de erro, documentação)
  fica em português.
- VII e a tabela da stack citam os nomes novos (`appointmentId`, `patientId`, `scheduling-service`).
Artefatos ajustados: os três serviços (renomeados para scheduling-service, history-service e
notification-service), a V1, o Dockerfile, o docker-compose.yml, o CI, a pasta postman/, o
README, os DAS, docs/arquitetura, docs/db, docs/roadmap.md, docs/adr/ (ADR-018) e os artefatos
vivos da F1 em specs/001-autenticacao.

VERSÃO 2.1.0 (2026-12-19) — TESTES E COLLECTION A CADA SPRINT
Tipo de bump: MINOR — ampliação material da definição de pronto, sem mudar princípio.
Motivo: a validação de ponta a ponta da Sprint 1 achou respostas sem teste que nenhum critério
de aceite enumerava (405 na rota do token, 404 fora do padrão, rotas do perfil local).
Acrescentado à definição de pronto:
- 6. Testes de unidade, de arquitetura e de integração para cada situação possível de cada
  funcionalidade entregue até a sprint, as novas e as anteriores, com a matriz de situações no
  relatório da sprint (ADR-016).
- 7. Collection do Postman com uma requisição por situação de cada endpoint disponível, executada
  sem falha duas vezes, e um print de cada resposta em postman/prints (ADR-017).
Artefatos ajustados: README, docs/roadmap.md, docs/adr/ (ADR-016 e ADR-017), docs/sprints/,
docs/auditoria/aderencia-ao-enunciado.md e a pasta postman/.

VERSÃO 2.0.0 (2026-12-16) — CONCEPÇÃO DA ARQUITETURA
Tipo de bump: MAJOR — a constituição passa a fixar uma arquitetura por serviço (VI) e uma API
por papel (stack), o que redefine princípios da versão de rascunho.
Motivo: a abordagem do projeto foi decidida na concepção, antes de qualquer código de
funcionalidade: a "Separação em mais de um serviço" do enunciado se reflete em tudo —
responsabilidade, arquitetura interna, estilo de API, banco e canal de mensageria de cada serviço.
Fixado:
- III. Autorização na borda de entrega do agendamento e no controller GraphQL do histórico; o
  pacienteId (hoje patientId, ADR-018) sempre derivado do token.
- IV. Uma responsabilidade por serviço (ADR-001), um banco por serviço (ADR-015) e integração só
  por eventos — Kafka para o histórico, RabbitMQ para as notificações (ADR-006).
- V. Caixa de saída com entrega por canal (ADR-009), tópico compactado com a consulta como chave,
  DLQ no RabbitMQ e DLT no Kafka, consumidores idempotentes (ADR-010).
- VI. Arquitetura por serviço, verificada por ArchUnit: Arquitetura Limpa no agendamento
  (ADR-002), camadas no histórico (ADR-003) e no notificações (ADR-004).
- Stack: REST no agendamento e GraphQL só no histórico (ADR-005); erros em ProblemDetail (RFC
  9457) e nos códigos GraphQL padronizados.
Artefatos coerentes com esta versão: README, docs/roadmap.md, docs/adr/ (ADR-001 a ADR-015),
specs F1–F6, docs/arquitetura/, docs/DAS/, docs/c4/, docs/db/, docs/referencias/,
docs/sdd/prompts-spec-kit.md, docker-compose.yml e os três módulos (esqueletos com as
regras ArchUnit do Princípio VI).

Rascunhos anteriores: 1.0.0 (2026-11-23, ratificação dos princípios) e 1.1.0 (2026-11-29,
MongoDB nas notificações), no histórico do Git.
-->

# Sistema Hospitalar — Tech Challenge Fase 3 · Constituição

Backend hospitalar em três microsserviços Spring Boot, separados exatamente como o enunciado
separa as responsabilidades: o **agendamento** cria e edita consultas, o **notificações** envia
lembretes ao paciente e o **histórico** armazena o histórico de consultas e o disponibiliza via
GraphQL. Autenticação e autorização por perfil (MÉDICO, ENFERMEIRO, PACIENTE) e integração
assíncrona por eventos — Kafka para o histórico, RabbitMQ para as notificações (ADR-006). O desenvolvimento segue Spec-Driven Development (SDD): a especificação
é a fonte da verdade e o código é a forma de cumpri-la.

## Core Principles

### I. Spec-First (NÃO NEGOCIÁVEL)

Nenhuma linha de código de produção pode ser escrita antes de existir, no repositório, a
`spec.md` que ela implementa. `plan.md` e `tasks.md` da funcionalidade MUST estar versionados
antes do primeiro commit de implementação dessa funcionalidade. Toda mudança de comportamento
MUST começar pela alteração da spec correspondente; corrigir o código e deixar a spec defasada
é violação. Specs vivem em `specs/NNN-nome/`, e mudanças de spec ficam registradas no histórico
do Git, nunca apagadas.

Racional: em SDD a spec é o contrato que o avaliador lê para conferir o sistema. Se o código
anda na frente, perde-se a única fonte verificável de intenção.

### II. Rastreabilidade Critério→Teste (NÃO NEGOCIÁVEL)

Todo critério de aceite de toda spec MUST ter ao menos um teste automatizado cujo nome carregue
o código do critério, no formato `F<n>_CA<m>_descricaoCurta` (exemplo:
`F2_CA3_conflitoDeHorarioRetornaErro`). Um critério sem teste correspondente bloqueia o fim da
sprint. `mvn verify` verde é condição de pronto, não opcional: build vermelho não entrega.

Racional: o nome do teste é o índice que liga a spec à prova. Quem lê a spec encontra o teste
sem procurar.

### III. Segurança por Padrão

Todo endpoint REST e toda operação GraphQL são autenticados por padrão; a liberação é explícita
e limitada a `/actuator/health`, `/actuator/info`, `/actuator/prometheus` e às ferramentas de
documentação (Swagger UI no agendamento, GraphiQL no histórico) em perfil local. Senhas MUST ser
persistidas apenas como hash BCrypt — nenhuma senha em texto puro, em nenhuma migração, fixture
ou teste. O JWT é RS256: o agendamento assina com a chave privada e os demais verificam com a
pública; a chave privada MUST vir de variável de ambiente ou volume, nunca do repositório.
A autorização MUST ser declarada por operação e refletir a matriz de permissões da spec F1 —
na borda de entrega do agendamento (infraestrutura, nunca no domínio nem nos casos de uso) e no
controller GraphQL do histórico. O `patientId` usado em qualquer consulta de paciente MUST ser
derivado do claim do token, nunca de argumento enviado pelo cliente. Nenhum segredo (senha,
chave, token) pode ser versionado; `*.pem` e `.env` ficam no `.gitignore`.

### IV. Autonomia de Serviço e Dados

Cada serviço tem uma responsabilidade e só ela, como o enunciado separa (ADR-001): o
**agendamento** é o único que escreve consultas (e o atendimento clínico delas) e o único que
conhece usuários e senhas; o **notificações** é o único que avisa o paciente; o **histórico** é
o único que responde a consultas sobre o histórico. Cada serviço MUST ter seu próprio banco, em
container próprio, com schema evoluído exclusivamente por migrações versionadas — Flyway nos
bancos relacionais, Mongock no MongoDB. Nenhum serviço pode ler ou escrever dado de outro
serviço, nem compartilhar conexão ou credencial de banco. A tecnologia de cada banco é livre e
MUST ser justificada em ADR; a fronteira não é negociável. A integração entre serviços MUST
acontecer somente por eventos — Kafka para o histórico, RabbitMQ para as notificações
(ADR-006) — nenhuma chamada síncrona entre serviços. O contrato de
evento MUST ser duplicado dentro de cada serviço; compartilhar um JAR de modelo é proibido,
porque acoplaria o ciclo de release dos serviços.

Racional: autonomia de dados e de responsabilidade é o que torna os três serviços
microsserviços de fato, e não um monólito distribuído.

### V. Mensageria Confiável

Eventos MUST ser publicados somente após o commit da transação que os originou, e o anúncio
MUST ser gravado na mesma transação do fato (caixa de saída, ADR-009): nunca se anuncia um fato
que não foi gravado, e nenhum fato gravado deixa de ser anunciado. Com dois brokers, a entrega
MUST ser registrada por canal, e um broker fora do ar MUST NOT segurar o outro (ADR-006).
Exchange, filas, tópico e mensagens MUST ser duráveis; o tópico do histórico MUST ser
compactado e ter a consulta como chave. Todo evento carrega `eventId` (UUID) e todo consumidor MUST ser idempotente,
porque a entrega é "pelo menos uma vez". Falha de processamento MUST sofrer retry com backoff e,
esgotado o retry, ir para a DLQ (RabbitMQ) ou para o tópico `.DLT` (Kafka) sem bloquear as
mensagens seguintes. A indisponibilidade de um
consumidor MUST NOT afetar o produtor.

### VI. Arquitetura por Serviço, Verificada em Build

Cada serviço tem a arquitetura que o seu papel pede, e ela MUST ser verificada por testes
ArchUnit que quebram o build quando violada — arquitetura que só existe em documento não existe.

- **scheduling-service (agendamento) — Arquitetura Limpa** (ADR-002). Quatro camadas concêntricas: `domain`
  (só JDK), `application` (só `domain`), `adapter` (`application` + `domain`) e
  `infrastructure` (o único pacote que pode importar Spring, JPA, Hibernate, Flyway, Spring AMQP,
  Spring Security, Nimbus/JOSE e Bean Validation). A dependência de código-fonte aponta sempre
  para dentro. Invariante que vale sempre mora na entidade; regra que depende do ponto de
  entrada mora no caso de uso. Entidade JPA (`*JpaEntity`) é classe separada da entidade de
  domínio, e DTO HTTP (`*Request`/`*Response`) é separado do record do caso de uso. Composição
  num ponto só (`infrastructure/main`).
- **history-service (histórico) — arquitetura em camadas, com GraphQL** (ADR-003). Pacotes por papel técnico:
  `controller` (os `@Controller` GraphQL, finos: validam, autorizam e delegam), `service`
  (regra de negócio e transação), `repository` (interfaces Spring Data), `entity`, `dto`,
  `mapper`, `messaging` (consumidor), `config`, `security`, `exception`. Controller não acessa
  repository; entidade JPA MUST NOT cruzar a borda da API — a resposta é sempre um DTO `record`
  montado dentro da transação.
- **notification-service (notificações) — camadas, sem API de negócio** (ADR-004). `messaging` (consumidor) →
  `service` → `repository`, mais `scheduler`, `mail`, `document` e `config`. O consumidor não
  contém regra; o agendador não acessa repositório diretamente.

Em todos: dependências injetadas por construtor (sem `@Autowired` em campo); todo nome que
o código define fica em inglês, inclusive os do domínio (`Appointment`, `schedule`, `reason`), as
tabelas, as propriedades e os campos do contrato, pelo glossário do ADR-018; comentários, logs,
mensagens de erro e documentação em português. Erros MUST ter
mensagem de negócio e nunca rastro de pilha: no REST, `ProblemDetail` (RFC 9457); no GraphQL,
os códigos padronizados `BAD_REQUEST`, `FORBIDDEN` e `NOT_FOUND`.

Racional: o enunciado avalia "código organizado, seguindo padrões de nomenclatura e
modularização". Duas arquiteturas distintas, cada uma no serviço em que faz sentido e cada uma
provada pelo build, são a evidência mais direta desse critério.

### VII. Operabilidade e Reprodutibilidade

`docker compose up` MUST subir a solução inteira em máquina limpa, sem passo manual além de
gerar o par de chaves RSA documentado no README. Cada serviço MUST expor `/actuator/health` e
`/actuator/prometheus`. Logs MUST carregar `appointmentId` e `eventId` no MDC, para rastrear um
evento pelos três serviços. Toda decisão de arquitetura MUST ser registrada como ADR numerado
em `docs/adr/`; decisão sem ADR é decisão não tomada.

## Stack Obrigatória

| Camada | Tecnologia fixada |
| --- | --- |
| Linguagem e build | Java 21 (LTS), Maven multi-módulo com `pom` pai |
| Framework | Spring Boot 4.2.0 (Web MVC, Validation, Data JPA / Data MongoDB, Actuator) — ADR-012 |
| Segurança | Spring Security 7 + OAuth2 Resource Server (JWT RS256) + BCrypt |
| API de escrita (agendamento) | REST com Spring Web MVC, erros em `ProblemDetail`, documentação springdoc-openapi — ADR-005 |
| API de leitura (histórico) | Spring for GraphQL, schema-first, `@BatchMapping`, GraphiQL em local — ADR-005 |
| Mensageria — histórico | Spring for Apache Kafka com Kafka em modo KRaft (tópico compactado, chave `appointmentId`, DLT) — ADR-006 |
| Mensageria — notificações | Spring AMQP com RabbitMQ 4 (topic exchange, fila durável, DLQ) — ADR-006 |
| Banco | PostgreSQL 16 (agendamento, histórico) · MongoDB 8 (notificações) — um banco por serviço, ADR-015 |
| Migrações de schema | Flyway (PostgreSQL) · Mongock (MongoDB) |
| Arquitetura verificada | ArchUnit (regras por serviço, Princípio VI) |
| Resiliência | Resilience4j (Retry, CircuitBreaker) |
| Observabilidade | Actuator + Micrometer Prometheus |
| E-mail de teste | Mailpit (SMTP falso com caixa de entrada web) |
| Testes | JUnit 5, Mockito, AssertJ, spring-security-test, `MockMvc`, `HttpGraphQlTester`, Testcontainers, Awaitility |
| Infra local | Docker Compose (3 serviços, 3 bancos, Kafka e a sua interface, RabbitMQ, Mailpit) |

Qualquer desvio desta tabela — troca de versão, de biblioteca ou de banco — MUST ser registrado
como ADR antes de ser implementado.

## Fluxo de Desenvolvimento e Definição de Pronto

O ciclo de cada funcionalidade segue os comandos do Spec Kit nesta ordem:

`/speckit-constitution` → `/speckit-specify` → `/speckit-clarify` → `/speckit-plan` →
`/speckit-tasks` → `/speckit-implement` → `/speckit-analyze`

Regras do fluxo:

- Um commit por tarefa do `tasks.md`, com mensagem que cite o identificador da tarefa.
- `/speckit-clarify` MUST ser executado sempre que a spec contiver marcador
  `[NEEDS CLARIFICATION]`; nenhum plano é gerado sobre spec com pergunta aberta.
- Todo `plan.md` MUST dizer em que serviço e em que camada (ou pacote) cada classe nova mora,
  segundo o Princípio VI. Plano que põe classe fora da arquitetura do seu serviço é recusado.
- `/speckit-analyze` MUST rodar antes de fechar a sprint, para checar consistência entre
  `spec.md`, `plan.md` e `tasks.md`.

**Definição de pronto** (todas as condições, sem exceção):

1. Todos os critérios de aceite da spec têm teste automatizado nomeado conforme o Princípio II,
   e `mvn verify` está verde — incluindo as regras ArchUnit do Princípio VI.
2. `spec.md`, `plan.md` e `tasks.md` da funcionalidade estão versionados e consistentes.
3. Toda decisão de arquitetura tomada no caminho tem ADR em `docs/adr/`, e o documento de
   arquitetura do serviço afetado (`docs/arquitetura/`) foi atualizado no mesmo commit.
4. O README reflete o estado atual (como rodar, endpoints, usuários de demonstração).
5. Nenhum segredo foi versionado (`git grep` por chave privada e senha em texto puro limpo).
6. Cada situação possível de cada funcionalidade entregue até a sprint, as novas e as das
   sprints anteriores, tem teste de unidade, de arquitetura e de integração verde, local e no
   CI. O relatório da sprint traz a matriz de situações, com cada situação e o seu teste
   ([ADR-016](../../docs/adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)).
7. A pasta `postman/` tem uma requisição por situação de cada endpoint disponível, com
   verificações automáticas, executada sem falha duas vezes seguidas, e um print de cada
   resposta, gerado da execução real
   ([ADR-017](../../docs/adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)).

## Governance

Esta constituição prevalece sobre qualquer outra prática, convenção pessoal ou sugestão de
ferramenta. Em conflito entre esta constituição e um plano, uma task ou um hábito de código, a
constituição ganha e o outro artefato MUST ser corrigido.

**Procedimento de emenda.** Uma emenda MUST: (a) ser proposta por escrito no próprio arquivo,
(b) receber bump de versão semântico, (c) registrar data e (d) ser descrita no Sync Impact
Report no topo do arquivo.

**Política de versionamento.** MAJOR para remoção ou redefinição incompatível de princípio ou
de governança; MINOR para novo princípio ou seção, ou ampliação material de orientação; PATCH
para esclarecimento, redação ou correção sem efeito semântico.

**Revisão de conformidade.** A cada fim de sprint, a definição de pronto do sprint MUST ser
conferida contra esta constituição, princípio por princípio. Violação encontrada em revisão
bloqueia o fechamento do sprint até ser corrigida ou explicitamente emendada aqui.

**Version**: 3.0.0 | **Ratified**: 2026-11-23 | **Last Amended**: 2026-12-19
