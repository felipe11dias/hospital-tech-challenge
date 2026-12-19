# Feature Specification: F6 — Operabilidade e entrega

**Feature Branch**: `006-operabilidade`

**Created**: 2026-12-16 · **Constituição**: 2.0.0

**Status**: Aprovada para planejamento (`/speckit-plan`)

**Serviços**: os três, e o repositório como entregável.

**Input**: User description: "Health checks, métricas, fila de mensagens com problema visível,
collection do Postman, documentação da API REST e README. Um professor clona o repositório, sobe
tudo e valida cada requisito em menos de 15 minutos, e encontra no repositório a arquitetura de
cada serviço e a prova automatizada de que ela é respeitada."

## Clarifications

### Session 2026-12-18

- Q: Os e-books das aulas que já estão em commits antigos da `main` descumprem a FR-013? → A: O
  histórico não é reescrito. A proibição de segredos continua valendo para todo o histórico; a de
  dado pessoal de quem entrega vale para a versão entregue e para os commits a partir de
  2026-12-18, com os commits antigos como exceção conhecida (FR-013, SC-006).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Avaliador sobe o sistema inteiro em uma máquina limpa (Priority: P1)

Um avaliador clona o repositório, segue o README e tem a solução completa rodando — três
serviços, três bancos, canal de mensagens e caixa de e-mail de teste — sem instalar Java nem
Maven e sem adivinhar nenhum passo.

**Why this priority**: se o sistema não sobe, nenhum outro requisito é avaliável.

**Independent Test**: numa máquina sem o projeto, clonar, seguir o README e ver os três serviços
saudáveis.

**Acceptance Scenarios**:

1. **CA1** — **Given** uma máquina com apenas Docker, **When** o avaliador executa o comando
   único documentado, **Then** os três serviços, os três bancos, o canal de mensagens e a caixa
   de e-mail de teste sobem.
2. **CA2** — **Given** o ambiente no ar, **When** consulta a saúde de cada serviço, **Then** cada
   um responde saudável, incluindo o estado do seu banco e do canal de mensagens.
3. **CA3** — **Given** o README, **When** procura os usuários de demonstração, **Then** encontra
   um por perfil, com senha, e autentica na primeira tentativa.
4. **CA4** — **Given** o README, **When** procura como gerar o par de chaves, **Then** encontra o
   comando exato, único passo manual antes de subir.

---

### User Story 2 - Avaliador valida cada requisito pela collection (Priority: P1)

O avaliador importa a collection, escolhe o ambiente local e executa as requisições por perfil,
inclusive as que devem falhar, sem montar requisição à mão nem copiar token.

**Why this priority**: entregável explícito do enunciado ("incluir collections do Postman").

**Independent Test**: importar collection e ambiente num Postman virgem e rodar tudo.

**Acceptance Scenarios**:

1. **CA5** — **Given** a collection importada, **When** executa a obtenção de token de um perfil,
   **Then** o token é salvo na variável de ambiente e usado pelas requisições seguintes.
2. **CA6** — **Given** a collection, **When** a percorre, **Then** encontra uma pasta por perfil e
   uma de cenários negativos, cobrindo a API REST do agendamento e a GraphQL do histórico.
3. **CA7** — **Given** a pasta de cenários negativos, **When** executada, **Then** cada requisição
   confirma o erro esperado: sem token, token adulterado, paciente pedindo histórico alheio,
   edição com versão desatualizada.
4. **CA8** — **Given** a collection, **When** executada do início ao fim em ambiente recém-subido,
   **Then** todos os testes embutidos passam.
5. **CA9** — **Given** o agendamento no ar, **When** o avaliador abre a documentação interativa da
   API REST, **Then** encontra todas as operações, os códigos de erro e como enviar o token.

---

### User Story 3 - Operador vê o que está acontecendo (Priority: P2)

Quem opera vê métricas, o estado das filas, as mensagens que falharam e consegue seguir um evento
pelos três serviços.

**Why this priority**: é o que permite demonstrar resiliência e diagnosticar falha na
apresentação.

**Independent Test**: provocar uma falha de processamento, achar a mensagem na fila de mensagens
mortas e seguir o mesmo identificador nos logs.

**Acceptance Scenarios**:

1. **CA10** — **Given** o ambiente no ar, **When** as métricas de um serviço são consultadas,
   **Then** estão em formato Prometheus, com requisições e consumo de mensagens.
2. **CA11** — **Given** uma mensagem que esgotou as tentativas, **When** o avaliador abre o painel
   do canal correspondente, **Then** a encontra entre as mensagens mortas daquele canal, com o
   fluxo principal seguindo.
3. **CA12** — **Given** uma consulta agendada, **When** os logs dos três serviços são
   inspecionados, **Then** a identificação da consulta e a do evento aparecem nas três pontas.
4. **CA13** — **Given** o banco ou o canal de mensagens indisponível, **When** a saúde é
   consultada, **Then** o serviço reporta não saudável, apontando o componente.

---

### User Story 4 - Entrega auditável (Priority: P2)

Quem avalia encontra no repositório o porquê de cada decisão, a arquitetura de cada serviço, as
specs que guiaram o código, a prova automatizada de que a arquitetura é respeitada e o relatório
de segurança.

**Why this priority**: sustenta "qualidade do código" e "documentação do projeto" do enunciado.

**Independent Test**: percorrer o repositório procurando esses artefatos, sem explicação externa.

**Acceptance Scenarios**:

1. **CA14** — **Given** o repositório, **When** procura as especificações, **Then** encontra uma
   pasta por funcionalidade com especificação, plano e tarefas.
2. **CA15** — **Given** o repositório, **When** procura as decisões, **Then** encontra um registro
   numerado por decisão, com contexto, decisão, alternativas e consequências.
3. **CA16** — **Given** o repositório, **When** procura a arquitetura de cada serviço, **Then**
   encontra um documento por serviço explicando camadas, fluxo de uma requisição e a aula de
   referência.
4. **CA17** — **Given** uma classe que viola a arquitetura do seu serviço, **When** a verificação
   automatizada roda, **Then** ela falha apontando a regra violada.
5. **CA18** — **Given** a interpretação das permissões, **When** procurada, **Then** está
   declarada no README.
6. **CA19** — **Given** a verificação de segurança automatizada contra o agendamento, **When** o
   relatório é consultado, **Then** não há alerta alto em aberto, e ele está no repositório.
7. **CA20** — **Given** o histórico de commits, **When** inspecionado, **Then** cada mensagem
   permite identificar a tarefa e a especificação correspondentes.

### Edge Cases

- Porta em uso na máquina do avaliador: o README lista as portas e como mudá-las.
- Ambiente sem as chaves: o agendamento falha ao iniciar com mensagem explícita.
- Banco mais lento que o serviço: o serviço espera e só reporta saudável com a conexão pronta.
- Collection executada duas vezes: continua passando, sem depender de estado externo.
- Alerta de segurança médio ou baixo: registrado no relatório com justificativa; só alto bloqueia.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Um único comando documentado MUST subir a solução completa em máquina com apenas
  Docker — sem Java nem Maven no avaliador.
- **FR-002**: Cada serviço MUST expor verificação de saúde que reflita o estado do seu banco e do
  canal de mensagens.
- **FR-003**: Cada serviço MUST expor métricas em formato padrão de coleta, com requisições e
  consumo de mensagens.
- **FR-004**: As mensagens mortas de cada canal — a fila das notificações e o tópico do histórico
  (ADR-006) — MUST ser inspecionáveis por painel web, com acesso documentado no README.
- **FR-005**: Os logs MUST carregar a identificação da consulta e a do evento, para rastrear um
  fluxo pelos três serviços.
- **FR-006**: O repositório MUST conter collection e ambiente exportados, com uma pasta por
  perfil e uma de cenários negativos, cobrindo REST e GraphQL.
- **FR-007**: A collection MUST salvar o token automaticamente e conter verificações automáticas
  de status e de código de erro.
- **FR-008**: O README MUST cobrir: o que é o sistema e quais requisitos atende; arquitetura dos
  três serviços e fluxo de eventos; como rodar (pré-requisitos, chaves, comando único, portas);
  usuários de demonstração; endpoints REST, documentação interativa e exemplos GraphQL;
  mensageria (exchange, filas, mensagens mortas, painéis); decisões e interpretação das
  permissões; testes, verificação de arquitetura e relatório de segurança.
- **FR-009**: Cada decisão de arquitetura MUST estar registrada como documento numerado.
- **FR-010**: A interpretação das permissões MUST estar declarada no README.
- **FR-011**: Uma verificação de segurança automatizada MUST rodar contra o agendamento, com
  relatório no repositório e nenhum alerta alto em aberto.
- **FR-012**: O repositório MUST ser público e o histórico de commits MUST associar cada commit à
  tarefa e à especificação.
- **FR-013**: Nenhum segredo (senha em texto puro, chave privada, token) MUST estar versionado,
  em nenhum ponto do histórico. Nenhum dado pessoal de quem entrega (e-mail, documento, material
  do curso com marca d'água pessoal) MUST estar na versão entregue nem em commit feito a partir de
  2026-12-18; nome e matrícula, quando a identificação da equipe os exigir, não contam. Os commits
  anteriores a essa data que trazem e-books das aulas são exceção conhecida, mantida para não
  reescrever o histórico público (auditoria da concepção, 5.1).
- **FR-014**: A verificação automatizada do projeto (`mvn verify`) MUST rodar a cada envio de
  código, com resultado visível no repositório.
- **FR-015**: A arquitetura de cada serviço — limpa no agendamento, camadas no histórico e nas
  notificações — MUST ser verificada por regras automatizadas que rodam dentro de FR-014.
- **FR-016**: A API REST do agendamento MUST ter documentação interativa gerada do código, com os
  códigos de erro e o esquema de autenticação.
- **FR-017**: O repositório MUST conter um documento de arquitetura por serviço.

### Key Entities

Não se aplica: esta funcionalidade não introduz entidades de domínio.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Um avaliador sobe o ambiente e valida todos os requisitos em menos de 15 minutos,
  só com o README e a collection.
- **SC-002**: Numa máquina limpa, o comando único leva os três serviços a saudáveis sem nenhuma
  intervenção além das chaves.
- **SC-003**: 100% das requisições da collection passam em ambiente recém-subido.
- **SC-004**: O README cobre os 8 tópicos de FR-008, por conferência item a item.
- **SC-005**: Zero alertas altos em aberto no relatório de segurança.
- **SC-006**: Zero segredos encontrados por busca automatizada em todo o histórico do repositório,
  e zero dados pessoais de quem entrega na versão entregue e nos commits desde 2026-12-18, fora da
  exceção registrada em FR-013.
- **SC-007**: Toda decisão citada no README tem o registro numerado correspondente.
- **SC-008**: Cada serviço tem ao menos uma regra de arquitetura automatizada por camada, e todas
  passam.

## Assumptions

- O avaliador tem Docker e Docker Compose; a compilação acontece dentro da imagem.
- A geração do par de chaves RSA é o único passo manual (Princípio III da constituição).
- Verificação de segurança com a varredura de linha de base do OWASP ZAP (Fase 3, Segurança,
  Aula 5, p. 6–7).
- Prometheus e Grafana em contêiner e gateway são desejáveis, não obrigatórios; as métricas em
  formato padrão são obrigatórias.
- Collection do Postman ("Postman ou similar" no enunciado); integração contínua no GitHub
  Actions.

## Out of Scope

- Implantação em nuvem, Kubernetes, alertas, SLO, rastreamento distribuído completo e testes de
  carga.

## Dependencies

- F1 a F5 implementadas, para que collection, README e varredura tenham o que cobrir.
- Constituição, Princípios VI (arquitetura verificada em build) e VII (operabilidade).

## Rastreabilidade com o enunciado

Trechos do [enunciado](../../docs/desafio/) atendidos por esta funcionalidade:

| Trecho | Requisitos e critérios |
| --- | --- |
| Entregável 1 — "Os endpoints devem estar funcionando [...] acesso seguro" | FR-001, FR-002, FR-011 |
| Entregável 2 — "Código organizado, seguindo padrões de nomenclatura, modularização" | FR-014, FR-015 |
| Entregável 3 — "descrição detalhada do projeto, incluindo arquitetura, endpoints da API, e instruções" | FR-008 a FR-010, FR-016, FR-017 |
| Entregável 4 — "collections do Postman (ou similar)" | FR-006, FR-007 |
| Entregável 5 — "Repositório aberto [...] com o código-fonte" | FR-012, FR-013 |
| Objetivo — "escalável, seguro"; §4 mensageria | FR-003 a FR-005 |

## Referências

Índice completo em [`docs/referencias`](../../docs/referencias/README.md).

- Decisões: [ADR-001](../../docs/adr/ADR-001-separacao-em-tres-servicos.md), [ADR-006](../../docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (mensagens mortas por canal), [ADR-011](../../docs/adr/ADR-011-interpretacao-das-permissoes.md) (permissões no README); constituição, Princípios VI e VII.
- Fase 1, Containers e Dockerização: [Aula 1](../../docs/referencias/aulas/fase-1/01-containers-e-dockerizacao/aula-01-introducao-ao-docker.pdf) (p. 9–10: Dockerfile *multistage*); [Aula 3](../../docs/referencias/aulas/fase-1/01-containers-e-dockerizacao/aula-03-orquestracao-de-conteineres-docker-compose.pdf) (p. 5–7: Compose, redes e volumes); [Aula 5](../../docs/referencias/aulas/fase-1/01-containers-e-dockerizacao/aula-05-seguranca-de-conteineres.pdf) (p. 5–9: varredura de imagem).
- Fase 1, Spring MVC: [Aula 5](../../docs/referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-05-boas-praticas-e-manutencao.pdf) (p. 3–5: OpenAPI).
- Fase 2, Testes: [Aula 4](../../docs/referencias/aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-04-testes-de-integracao.pdf) (p. 4–11); [Aula 5 — ponta a ponta](../../docs/referencias/aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-05-testes-end-to-end-e2e.pdf).
- Fase 3: [Monitoramento, Aula 4](../../docs/referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-04-monitoramento-e-escalabilidade.pdf) (p. 8: métricas centralizadas; p. 12: Prometheus); [Segurança, Aula 5](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-05-teste-de-seguranca-e-hardening.pdf) (p. 6–7: OWASP ZAP; p. 7: OWASP Top 10).
- Projetos de referência: [`postech-fase2-restaurantes-app`](../../docs/referencias/projetos/postech-fase2-restaurantes-app/) (regras ArchUnit, collection, relatórios) e [`postech-restaurantes-app`](../../docs/referencias/projetos/postech-restaurantes-app/) (regras ArchUnit de camadas).
