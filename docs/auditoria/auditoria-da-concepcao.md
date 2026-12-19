# Auditoria da concepção — 2026-12-16

Conferência da Sprint 0 antes do primeiro código de funcionalidade: como o enunciado foi lido,
de onde vem cada decisão, se os artefatos dizem a mesma coisa e o que ficou pendente. Serve para
quem avalia o projeto e para quem começa a Sprint 1.

## 1. Abordagem

A concepção fixou, na [constituição 2.0.0](../../.specify/memory/constitution.md), que a
"Separação em mais de um serviço" do enunciado se reflete em tudo:

| Serviço | Arquitetura | API | Banco | Canal de entrada |
| --- | --- | --- | --- | --- |
| agendamento | Arquitetura Limpa ([ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md)) | REST | PostgreSQL | — (é o produtor) |
| histórico | camadas ([ADR-003](../adr/ADR-003-camadas-no-historico.md)) | GraphQL, só leitura | PostgreSQL | Kafka ([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)) |
| notificações | camadas ([ADR-004](../adr/ADR-004-camadas-no-notificacoes.md)) | nenhuma | MongoDB | RabbitMQ (ADR-006) |

Cada escolha tem um ADR com alternativas recusadas e uma seção de referências que aponta a aula
(fase, disciplina, aula e página) ou o projeto de referência em que se apoia.

## 2. Leitura do enunciado

Conferida contra [`docs/desafio/`](../desafio/). Três trechos admitem mais de uma leitura; a
escolha e o risco de cada um:

| Trecho do enunciado | Leitura adotada | Risco e mitigação |
| --- | --- | --- |
| §2 — "Serviço de Agendamento: médicos e enfermeiros poderão registrar novas consultas e modificar consultas existentes", **dentro** da seção "Consultas e Histórico do Paciente com GraphQL" | REST no agendamento; GraphQL para as consultas flexíveis do histórico | O título da seção pode sugerir GraphQL também na escrita. Justificado no [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) e a declarar no README. Os requisitos de GraphQL (listar todos ou só os futuros) são atendidos |
| §3 — "Serviço de histórico (opcional): armazena o histórico de consultas e disponibiliza dados via GraphQL" | O histórico é o **único** serviço com GraphQL, e só de leitura | Nenhum |
| §1 — "Médicos: podem visualizar e editar o histórico de consultas" | `POST /api/v1/consultas/{id}/atendimento` no agendamento; o histórico recebe pelo anúncio | A edição não acontece "no serviço de histórico". O [ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md) explica por que o dono da escrita é o agendamento (ADR-001) |
| §4 — "comunicação assíncrona com RabbitMQ ou Kafka" | Os dois, cada um pela sua responsabilidade | O "ou" pode ser lido como "um dos dois". O ADR-006 mostra por que cada consumidor pede um broker diferente; o custo (dois brokers no ambiente local) está registrado |

O restante (autenticação básica, três perfis, mensagem ao criar ou editar, lembrete,
entregáveis) não admite leitura alternativa. A rastreabilidade de cada item até as specs está no
[roadmap](../roadmap.md#o-que-o-desafio-pede).

## 3. Fontes consultadas

Tudo o que fundamenta as decisões está guardado no repositório, com índice em
[`docs/referencias`](../referencias/README.md):

- **63 e-books** das Fases 1, 2 e 3 da Pós-Tech, um por aula, por fase e disciplina. As
  videoaulas ficam no portal.
- **4 projetos de referência** do GitHub: os Tech Challenges das Fases 1 (camadas) e 2
  (Arquitetura Limpa), o curso de Spring Security 7 e um projeto mínimo em Spring Boot 4.
- **6 RFCs** que definem os contratos HTTP e do token.

Cobertura das disciplinas da Fase 3 pelas decisões:

| Disciplina | Onde o projeto usa | Onde o projeto **não** usa, e por quê |
| --- | --- | --- |
| Segurança (Aulas 1 a 5) | F1, ADR-007, ADR-013; testes de autorização e OWASP ZAP na F6 | API Gateway e mTLS (Aula 4): só dois serviços expõem API ao cliente |
| gRPC e GraphQL (Aulas 1 a 4) | GraphQL no histórico (F5, ADR-005) | gRPC: não há chamada síncrona entre serviços (ADR-001) |
| Arquitetura distribuída e resiliência (Aulas 1 a 4) | Banco por serviço, circuit breaker no SMTP, Prometheus (ADR-015, F4, F6) | Bulkhead e rate limit: sem carga que os justifique |
| Mensageria (Aulas 1 a 5) | Kafka no histórico, RabbitMQ nas notificações (ADR-006) | — |

Padrões que as aulas não cobrem — caixa de saída transacional, consumidor idempotente, CQRS —
são citados dos autores (Richardson, Hohpe e Woolf), listados no índice de referências.

## 4. Consistência entre os artefatos

| Verificação | Como | Resultado |
| --- | --- | --- |
| Constituição × ADRs | Cada princípio que cita um ADR aponta o número certo, e a tabela de stack bate com os ADRs 005, 006, 012 e 015 | coerente |
| ADRs × specs | Cada FR que depende de uma decisão cita o ADR (ex.: F2 FR-010 → ADR-009; F5 FR-017 → ADR-006) | coerente |
| Specs × modelo de dados | Tabelas e colunas citadas nas specs existem nos DBML de [`docs/db`](../db/README.md) (`evento_entrega`, `registrado_por_usuario_id`, `cancelado_por_usuario_id`) | coerente |
| Arquitetura × DAS × C4 | Nomes de classe e de pacote iguais em [`arquitetura/`](../arquitetura/README.md), [`DAS/`](../DAS/DAS-sistema-distribuido.md) e [`c4/`](../c4/) | coerente |
| Contrato de mensageria | Tópico, exchange, filas, DLQ e DLT iguais no ADR-006, no roadmap, nos DAS e no `docker-compose.yml` | coerente |
| Citações de aula | Cada citação aponta um PDF que existe em `docs/referencias/aulas` e a página confere com o texto extraído | conferido |
| Links internos | Verificador de links e âncoras sobre os `.md` | ver [relatório da Sprint 0](../sprints/sprint-0-relatorio.md#3-verificação-da-definição-de-pronto) |
| Arquitetura × código | Pacotes de [`arquitetura/`](../arquitetura/README.md) iguais aos dos três módulos; regras da seção 6 de cada documento implementadas em ArchUnit | coerente: 54 regras verdes, e uma violação proposital quebra o build |
| Parâmetros técnicos | Varredura, tentativas, retenção e circuit breaker iguais nos DAS e no roadmap | coerente |

Atenção ao citar: a Aula 4 de Segurança da Fase 3, apesar do título "Configurando Spring
Security", trata de API Gateway (Kong) e mTLS (p. 3–8). A configuração do Spring Security em que o
projeto se apoia está na Aula 1 (p. 5–18), e a Aula 4 aparece só como alternativa não adotada.

## 5. Achados

### 5.1 E-books com dado pessoal, num repositório público

Os e-books em `docs/referencias/aulas/` são material do curso, licenciado para o aluno, e cada
página traz uma marca d'água com o nome, o RM e o e-mail de quem baixou. O repositório é público
por exigência do enunciado. Versioná-los expõe dado pessoal e redistribui material protegido.

O PDF do enunciado (`docs/desafio/`) não tem a marca.

**Tratamento:**

1. **Executado.** Os e-books ficam só na máquina local: `docs/referencias/aulas/` está no
   `.gitignore`, e a F6 FR-013 (nenhum dado pessoal de quem entrega versionado) passa a valer
   também para eles. O índice continua útil: os links resolvem para quem tem a pasta, e cada
   e-book pode ser baixado de novo no portal da FIAP.
2. **Histórico mantido, por decisão do autor (2026-12-18).** Dezoito desses PDFs continuam em
   commits antigos da `main` (a pasta `docs/aulas`, antes da organização por fase). Tirá-los
   exigiria reescrever o histórico (`git filter-repo`) e `push --force`, invalidando os clones
   existentes; o autor preferiu preservar o histórico. Nenhum commit novo versiona e-book. A F6
   FR-013 e o SC-006 pedem "nenhum ponto do histórico", então a decisão ainda precisa ser
   conciliada com a spec antes da Sprint 6 (ver as pendências).
3. A documentação cita as aulas por título e página, resumindo, sem transcrever; ela não
   depende dos PDFs estarem publicados.

### 5.2 Projetos de referência copiados

Os quatro projetos em `docs/referencias/projetos/` são do próprio autor e públicos. Foram
copiados sem a pasta `.git` e conferidos: nenhuma chave privada nem arquivo `.pem`/`.key`.

## 6. Pendências

| Pendência | Por que ficou | Como resolver |
| --- | --- | --- |
| Conciliar a F6 FR-013 e o SC-006 com o histórico mantido (5.1) | Os commits antigos ainda têm os PDFs com marca d'água | Antes da Sprint 6: ajustar a redação da spec ou reescrever o histórico |
| Validar o ADR-005 com o professor | O título da §2 do enunciado admite outra leitura | Pergunta nas lives ou no Discord, antes da Sprint 2 |
| Videoaulas | Ficam no portal; não são distribuídas como arquivo | Consultar no portal quando necessário |
| Subir a infraestrutura com o Docker | O Docker Desktop não estava em execução na conferência | `docker compose up -d` e conferir os painéis |
| Mongock com a geração 4 do Spring Boot | O Mongock 5.5.1 declara suporte ao Spring Data MongoDB 4 | Provar na Sprint 3, com o primeiro changelog; alternativa no [DAS das notificações](../DAS/DAS-notificacoes.md#7-riscos-e-pontos-de-atenção) |
