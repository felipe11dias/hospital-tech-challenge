# Feature Specification: F2 — Agendar consulta

**Feature Branch**: `002-agendar-consulta`

**Created**: 2026-12-16 · **Constituição**: 2.0.0

**Status**: Aprovada para planejamento (`/speckit-plan`)

**Serviço**: `agendamento-service` — o único que cria consultas (ADR-001). Exposto por REST
(ADR-005), construído em Arquitetura Limpa (ADR-002).

**Input**: User description: "Médicos e enfermeiros registram novas consultas informando
paciente, médico, data e hora e motivo. A consulta nasce com status AGENDADA. A data precisa ser
futura, o médico não pode ter duas consultas no mesmo horário e paciente não agenda. Cada
consulta agendada é anunciada ao resto do sistema, sem nunca anunciar o que não foi gravado e sem
nunca deixar de anunciar o que foi."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Profissional agenda uma consulta (Priority: P1)

Um enfermeiro na recepção, ou um médico, registra uma consulta para um paciente cadastrado,
escolhendo o médico, a data e a hora e informando o motivo. A consulta passa a existir com status
AGENDADA e o fato é anunciado, para que o paciente seja avisado (F4) e o histórico atualizado (F5).

**Why this priority**: é a operação central; sem ela não há o que notificar, modificar ou
consultar.

**Independent Test**: autenticar um enfermeiro, agendar e verificar a consulta AGENDADA e o
anúncio emitido.

**Acceptance Scenarios**:

1. **CA1** — **Given** um ENFERMEIRO autenticado e um paciente e um médico existentes, **When**
   agenda uma consulta para data e hora futuras, **Then** a consulta é criada com status
   AGENDADA, versão 1 e os dados informados; a resposta indica onde a consulta pode ser lida e
   qual é a sua versão; e um anúncio de "consulta agendada" é emitido.
2. **CA2** — **Given** um MÉDICO autenticado, **When** agenda uma consulta válida, **Then** o
   resultado é o mesmo.

---

### User Story 2 - Agendamento inválido é recusado sem efeito colateral (Priority: P1)

Se os dados violam uma regra, nada é gravado e nada é anunciado, e a resposta diz qual regra foi
violada.

**Why this priority**: agendamento que grava pela metade ou anuncia fato inexistente gera e-mail
errado e histórico sujo.

**Independent Test**: tentar cada violação e verificar que a base não mudou e nenhum anúncio
saiu.

**Acceptance Scenarios**:

1. **CA3** — **Given** um médico com consulta AGENDADA às 14:30 de uma data, **When** alguém tenta
   agendar outra para o mesmo médico no mesmo instante, **Then** recebe erro de conflito de
   agenda, nada é gravado e nada é anunciado.
2. **CA4** — **Given** data e hora já passadas, **When** tenta agendar, **Then** recebe erro de
   validação com a mensagem "dataHora deve ser futura", nada é gravado e nada é anunciado.
3. **CA5** — **Given** um paciente inexistente, **When** tenta agendar, **Then** recebe erro de
   recurso não encontrado e nada é gravado.
4. **CA6** — **Given** um médico inexistente, **When** tenta agendar, **Then** recebe erro de
   recurso não encontrado e nada é gravado.
5. **CA7** — **Given** um motivo com mais de 500 caracteres, **When** tenta agendar, **Then**
   recebe erro de validação e nada é gravado.

---

### User Story 3 - Paciente não agenda (Priority: P2)

O agendamento é ato do hospital, não do paciente.

**Why this priority**: regra de autorização explícita do enunciado.

**Independent Test**: autenticar um paciente, tentar agendar e verificar a recusa.

**Acceptance Scenarios**:

1. **CA8** — **Given** um PACIENTE autenticado, **When** tenta agendar, **Then** recebe recusa por
   falta de autorização e nada é criado.
2. **CA9** — **Given** nenhuma credencial, **When** tenta agendar, **Then** recebe recusa por falta
   de autenticação.

---

### User Story 4 - Leitura da consulta recém-escrita (Priority: P2)

Quem agendou pode ler a consulta no próprio agendamento, para conferir os dados e obter a versão
atual antes de uma edição (F3). Listas e filtros por período não existem aqui: são do histórico
(F5).

**Why this priority**: é o que permite ao cliente editar com controle de versão; não é a leitura
do histórico.

**Independent Test**: agendar, ler pelo identificador e conferir dados e versão.

**Acceptance Scenarios**:

1. **CA10** — **Given** uma consulta recém-criada, **When** um MÉDICO ou ENFERMEIRO a lê pelo
   identificador, **Then** recebe paciente, médico, data e hora, status AGENDADA, motivo, quem
   registrou e a versão 1, sem dados internos de persistência.
2. **CA11** — **Given** um PACIENTE autenticado, **When** tenta ler uma consulta no agendamento,
   **Then** recebe recusa por falta de autorização — o paciente consulta as suas no histórico.
3. **CA12** — **Given** um identificador que não existe, **When** é lido, **Then** recebe erro de
   recurso não encontrado.

---

### User Story 5 - Todo agendamento gravado é anunciado exatamente uma vez (Priority: P1)

O anúncio nunca descreve uma consulta que não foi gravada e nunca se perde depois que ela foi.

**Why this priority**: é o requisito 4 do enunciado ("enviar uma mensagem ao serviço de
notificações quando uma consulta for criada").

**Independent Test**: provocar falha antes e depois da gravação e verificar o anúncio.

**Acceptance Scenarios**:

1. **CA13** — **Given** uma falha que desfaz a gravação depois de a consulta ter sido montada,
   **When** o agendamento termina em erro, **Then** não há consulta, não há anúncio pendente e
   nada é publicado.
2. **CA14** — **Given** um dos canais de mensagens (ou os dois) indisponível no momento do
   agendamento, **When** a consulta é gravada, **Then** o agendamento responde com sucesso, a
   entrega daquele canal fica registrada como pendente e é publicada quando o canal volta, sem
   atrasar a entrega no outro canal.
3. **CA15** — **Given** um agendamento feito por um ENFERMEIRO, **When** o anúncio é publicado,
   **Then** ele identifica quem registrou (identificação, nome e perfil), e a consulta guarda essa
   autoria como referência ao usuário.

### Edge Cases

- Consulta CANCELADA no mesmo horário não ocupa a agenda: o agendamento é permitido.
- Só um dos canais de mensagem fora do ar: o anúncio sai pelo outro na hora, e pelo que estava
  fora assim que ele volta.
- O mesmo paciente com outro médico no mesmo horário é permitido neste escopo.
- Motivo ausente é aceito; motivo é opcional.
- Data e hora iguais ao instante atual não são futuras: recusadas.
- Duas requisições simultâneas para o mesmo médico e instante: uma vence, a outra recebe conflito
  de agenda — a garantia está também na base, não só na verificação prévia.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: MEDICO e ENFERMEIRO MUST poder criar uma consulta informando paciente, médico, data
  e hora, e opcionalmente o motivo.
- **FR-002**: O sistema MUST recusar a criação por PACIENTE, com erro de falta de autorização.
- **FR-003**: A consulta MUST nascer com status AGENDADA e versão 1.
- **FR-004**: Data e hora não estritamente futuras MUST ser recusadas com erro de validação (RN1).
- **FR-005**: Consulta para médico que já tenha outra consulta não cancelada no mesmo instante MUST
  ser recusada com erro de conflito (RN2), inclusive sob requisições simultâneas.
- **FR-006**: Paciente ou médico inexistente MUST resultar em erro de recurso não encontrado.
- **FR-007**: Motivo com mais de 500 caracteres MUST ser recusado com erro de validação.
- **FR-008**: Quando qualquer regra for violada, o sistema MUST NOT persistir nada e MUST NOT
  emitir anúncio.
- **FR-009**: Para cada consulta gravada, o sistema MUST emitir exatamente um anúncio de "consulta
  agendada", com: identificador único do anúncio, identificação e versão da consulta, paciente
  (identificação, nome e e-mail), médico (identificação, nome e especialidade), data e hora,
  status, motivo e quem registrou (identificação, nome e perfil). O anúncio MUST carregar tudo o
  que os consumidores exibem, porque nenhum deles pode consultar o agendamento.
- **FR-010**: O anúncio MUST ser registrado na mesma unidade de gravação da consulta e MUST NOT
  ser publicado antes de a gravação ser confirmada; anúncio registrado e não publicado MUST ser
  publicado depois, sem intervenção manual (ADR-009). Há dois canais de destino — um para o
  histórico e outro para as notificações (ADR-006): a entrega MUST ser exatamente uma por canal,
  e a indisponibilidade de um canal MUST NOT impedir nem atrasar a entrega no outro.
- **FR-011**: MEDICO e ENFERMEIRO MUST poder ler uma consulta pelo identificador, recebendo os
  dados e a versão atual; PACIENTE MUST NOT. Listagens e filtros não são oferecidos por este
  serviço (são F5).
- **FR-012**: Quem criou a consulta MUST ser registrado como **referência ao usuário** autenticado,
  não como cópia do login.

### Regras de negócio

- **RN1**: `dataHora` deve ser futura.
- **RN2**: um médico não pode ter duas consultas não canceladas no mesmo instante.
- **RN3**: PACIENTE não agenda.

### Key Entities

- **Consulta**: encontro marcado entre paciente e médico. Data e hora, status (AGENDADA,
  CANCELADA, REALIZADA), motivo, versão e referência a quem a registrou. As observações clínicas
  não ficam aqui: são o Atendimento (F3).
- **Anúncio**: o fato gravado junto com a consulta e publicado depois; identificação (é o
  identificador do anúncio), tipo, conteúdo e instante do fato.
- **Entrega por canal**: a situação da publicação de um anúncio em cada canal (histórico e
  notificações): pendente ou publicada, tentativas e último erro.
- **Paciente** e **Médico**: cadastros de F1.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Um enfermeiro conclui um agendamento válido em uma única operação.
- **SC-002**: 100% dos critérios de aceite têm teste automatizado nomeado com o código do critério.
- **SC-003**: Em 100% das tentativas inválidas, a contagem de consultas e de anúncios pendentes
  permanece inalterada.
- **SC-004**: Para toda consulta criada existe exatamente um anúncio de agendamento registrado —
  nunca zero, nunca dois — e uma entrega por canal; cada entrega é publicada mesmo que o seu canal
  esteja fora do ar no momento do agendamento.
- **SC-005**: Mensagens de erro identificam a regra violada e não contêm rastro de pilha.

## Assumptions

- Conflito de agenda por igualdade exata de instante; sobreposição parcial fora do escopo
  (duração assumida de 30 minutos, não modelada).
- CANCELADA libera o horário; REALIZADA não conflita com horário futuro.
- Paciente e médico são cadastros de carga inicial (F1).
- Datas e horas trafegam com deslocamento de fuso explícito.
- Sem salas, convênio, pagamento ou equipamentos.

## Out of Scope

- Remarcação, cancelamento e atendimento (F3).
- Envio de e-mail (F4) e listagem do histórico (F5): esta spec termina no anúncio publicado.

## Dependencies

- F1 para identidade, perfil e identificação do autor.
- Contrato REST e formato do anúncio: [roadmap, seção Contratos](../../docs/roadmap.md#contratos).
- Consumidores do anúncio: F4 e F5.

## Rastreabilidade com o enunciado

Trechos do [enunciado](../../docs/desafio/) atendidos por esta funcionalidade:

| Trecho | Requisitos e critérios |
| --- | --- |
| §2 — "médicos e enfermeiros poderão registrar novas consultas" | FR-001, FR-002 · CA1, CA2, CA8, CA9 |
| §3 — "Serviço de Agendamento: responsável pela criação [...] das consultas" | FR-001, FR-003 a FR-008 · CA1–CA7 |
| §4 — "deve enviar uma mensagem ao serviço de notificações quando uma consulta for criada" | FR-009, FR-010 · CA13–CA15 |
| §1 — "Pacientes: podem visualizar apenas as suas consultas" (e não agendam) | FR-002, FR-011 · CA8, CA11 |

## Referências

Índice completo em [`docs/referencias`](../../docs/referencias/README.md).

- Decisões: [ADR-002](../../docs/adr/ADR-002-arquitetura-limpa-no-agendamento.md) (Arquitetura Limpa), [ADR-005](../../docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) (REST), [ADR-006](../../docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (dois canais), [ADR-009](../../docs/adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) (caixa de saída), [ADR-013](../../docs/adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) (autoria por referência).
- Fase 1, Spring MVC: [Aula 3](../../docs/referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-03-introducao-as-apis-restful.pdf) (p. 6–10: recursos e códigos HTTP); [Aula 4](../../docs/referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-04-desenvolvimento-de-apis-restful-com-spring-mvc.pdf) (p. 4: `@Valid` e `@ExceptionHandler`).
- Fase 2, Clean Architecture: [Aula 3](../../docs/referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-03-a-camada-entidades.pdf) (p. 5–14: entidade que valida o próprio estado; caso de uso testado com gateway simulado); [Aula 5](../../docs/referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-05-paradigmas-de-programacao-e-de-componentes.pdf) (p. 6: casos de uso que geram eventos).
- Fase 2: [Spring Data, Aula 3](../../docs/referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-03-integracao-com-sql-mysql.pdf) (p. 10: transações); [Modelagem, Aula 3 — índices](../../docs/referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-03-indice-procedures-functions-e-views.pdf) (índice único parcial da RN2).
- Fase 3, Mensageria: [Aula 1](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf) (p. 5–9); [Aula 3](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (p. 5: chave e partição); [Aula 5](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) (p. 8: exchange *topic*).
- Projeto de referência: [`postech-fase2-restaurantes-app`](../../docs/referencias/projetos/postech-fase2-restaurantes-app/docs/arquitetura/README.md) — casos de uso, gateways e presenters.
- Normas: [RFC 9110](../../docs/referencias/normas/rfc9110.txt) (`201 Created`, `Location`, `ETag`), [RFC 9457](../../docs/referencias/normas/rfc9457.txt) (corpo de erro).
