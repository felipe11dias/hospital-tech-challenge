# Feature Specification: F3 — Modificar consulta e registrar atendimento

**Feature Branch**: `003-modificar-consulta`

**Created**: 2026-12-16 · **Constituição**: 2.0.0

**Status**: Aprovada para planejamento (`/speckit-plan`)

**Serviço**: `agendamento-service` — o único que edita consultas e o único escritor do atendimento
clínico (ADR-001, ADR-011). REST (ADR-005), Arquitetura Limpa (ADR-002).

**Input**: User description: "Médicos e enfermeiros modificam consultas existentes: remarcam,
trocam o médico e cancelam. Só o médico registra o atendimento — observações clínicas e a
marcação de REALIZADA —, que é a leitura do projeto para 'médicos podem editar o histórico'.
Consulta cancelada ou realizada não muda mais, e duas edições simultâneas não se sobrescrevem.
Cada alteração é anunciada, e o histórico a reflete."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Profissional remarca uma consulta (Priority: P1)

Um enfermeiro ou médico muda a data e a hora de uma consulta AGENDADA, ou troca o médico. A
consulta vale com os novos dados, a versão aumenta e a alteração é anunciada.

**Why this priority**: é o "modificar consultas existentes" do enunciado.

**Independent Test**: criar, remarcar como enfermeiro e verificar data, versão e anúncio.

**Acceptance Scenarios**:

1. **CA1** — **Given** uma consulta AGENDADA na versão 1, **When** um ENFERMEIRO a remarca para
   outra data futura informando a versão 1, **Then** a data muda, a versão passa a 2 e um anúncio
   de "consulta reagendada" é emitido.
2. **CA2** — **Given** uma consulta AGENDADA, **When** um ENFERMEIRO troca o médico por outro
   existente, **Then** o médico muda, a versão incrementa e o anúncio de reagendamento é emitido.
3. **CA3** — **Given** uma consulta AGENDADA, **When** um MÉDICO a remarca, **Then** o resultado é
   o mesmo.
4. **CA4** — **Given** um horário em que o médico de destino já tem consulta não cancelada,
   **When** a remarcação é tentada, **Then** recebe erro de conflito de agenda e nada muda.
5. **CA5** — **Given** uma data no passado, **When** a remarcação é tentada, **Then** recebe erro
   de validação e nada muda.

---

### User Story 2 - Médico registra o atendimento (Priority: P1)

Depois de atender, o médico registra as observações clínicas e marca a consulta como REALIZADA.
É a leitura do projeto para "médicos podem editar o histórico" (ADR-011): o registro acontece no
agendamento e chega ao histórico pelo anúncio.

**Why this priority**: é o que diferencia MÉDICO de ENFERMEIRO no enunciado.

**Independent Test**: registrar como médico (sucesso) e como enfermeiro (recusa).

**Acceptance Scenarios**:

1. **CA6** — **Given** um ENFERMEIRO autenticado, **When** tenta registrar o atendimento, **Then**
   recebe recusa por falta de autorização e nada muda.
2. **CA7** — **Given** uma consulta AGENDADA e um MÉDICO autenticado, **When** registra o
   atendimento com observações, **Then** a consulta passa a REALIZADA, as observações ficam
   gravadas com o médico que as registrou, a versão incrementa e um anúncio de "consulta
   realizada" é emitido carregando as observações.
3. **CA8** — **Given** um PACIENTE autenticado, **When** tenta registrar o atendimento, **Then**
   recebe recusa por falta de autorização.
4. **CA9** — **Given** observações vazias, **When** o registro é tentado, **Then** recebe erro de
   validação: observação é obrigatória para marcar REALIZADA.

---

### User Story 3 - Cancelamento (Priority: P2)

Médico ou enfermeiro cancela uma consulta, com motivo opcional. Ela deixa de ocupar a agenda e o
lembrete do paciente é descartado (F4).

**Why this priority**: fecha o ciclo de vida e libera agenda.

**Independent Test**: cancelar e verificar status, anúncio e horário livre.

**Acceptance Scenarios**:

1. **CA10** — **Given** uma consulta AGENDADA, **When** um ENFERMEIRO a cancela informando o
   motivo, **Then** ela passa a CANCELADA, o motivo e quem cancelou ficam registrados, a versão
   incrementa e um anúncio de "consulta cancelada" é emitido.
2. **CA11** — **Given** uma consulta CANCELADA, **When** alguém agenda outra para o mesmo médico
   e instante, **Then** o agendamento é permitido.
3. **CA12** — **Given** um PACIENTE autenticado, **When** tenta cancelar, **Then** recebe recusa
   por falta de autorização.

---

### User Story 4 - Transições inválidas e edição concorrente são barradas (Priority: P2)

Consulta CANCELADA ou REALIZADA não aceita mudanças, e duas edições a partir da mesma versão não
se sobrescrevem em silêncio.

**Why this priority**: protege o registro clínico, a informação mais sensível do sistema.

**Independent Test**: tentar cada transição proibida; submeter duas edições da mesma versão.

**Acceptance Scenarios**:

1. **CA13** — **Given** uma consulta CANCELADA, **When** alguém tenta remarcá-la, **Then** recebe
   erro de regra de negócio e nada muda.
2. **CA14** — **Given** uma consulta REALIZADA, **When** alguém tenta remarcá-la ou cancelá-la,
   **Then** recebe erro de regra de negócio e nada muda.
3. **CA15** — **Given** uma consulta CANCELADA, **When** um MÉDICO tenta registrar o atendimento,
   **Then** recebe erro de regra de negócio.
4. **CA16** — **Given** duas edições da mesma consulta feitas a partir da mesma versão, **When**
   ambas são submetidas, **Then** a primeira é aplicada e a segunda falha por versão divergente,
   sem sobrescrever a primeira.
5. **CA17** — **Given** uma edição que não informa a versão que está alterando, **When** é
   submetida, **Then** é recusada por falta da versão, e nada muda.

### Edge Cases

- Remarcar para a mesma data e hora: aceito como alteração, versão incrementa, anúncio emitido.
- Remarcação sem nenhum campo: erro de validação.
- Trocar o médico de consulta AGENDADA cuja data já passou: recusado pela regra de data futura.
- Consulta inexistente: erro de recurso não encontrado.
- Segundo registro de atendimento: recusado, porque a consulta já está REALIZADA.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: MEDICO e ENFERMEIRO MUST poder alterar a data e hora e/ou o médico de uma consulta
  AGENDADA.
- **FR-002**: MEDICO e ENFERMEIRO MUST poder cancelar uma consulta AGENDADA, com motivo opcional.
- **FR-003**: Somente MEDICO MUST poder registrar o atendimento — observações clínicas e marcação
  de REALIZADA.
- **FR-004**: PACIENTE MUST ser recusado por falta de autorização em todas estas operações.
- **FR-005**: A remarcação MUST seguir as regras de F2: data estritamente futura e agenda livre no
  médico de destino.
- **FR-006**: Alteração sobre consulta CANCELADA ou REALIZADA MUST ser recusada com erro de regra
  de negócio.
- **FR-007**: Observações clínicas não vazias MUST ser exigidas para marcar REALIZADA.
- **FR-008**: Toda alteração aceita MUST incrementar a versão.
- **FR-009**: Edição concorrente MUST ser detectada por controle otimista de versão: a alteração
  feita a partir de versão que não é mais a atual MUST ser recusada, sem perder a anterior.
- **FR-010**: Toda alteração aceita MUST emitir exatamente um anúncio após a gravação confirmada,
  do tipo correspondente (reagendada, cancelada ou realizada), registrado na mesma unidade de
  gravação (como F2 FR-010). O anúncio MUST carregar as observações clínicas e o motivo do
  cancelamento, porque o histórico os exibe e não pode consultar o agendamento (F5 FR-004 e
  FR-010).
- **FR-011**: Alteração recusada MUST NOT emitir anúncio nem alterar a base.
- **FR-012**: Consulta inexistente ou médico de destino inexistente MUST resultar em erro de
  recurso não encontrado.
- **FR-013**: As transições permitidas MUST ser exatamente: AGENDADA → AGENDADA (remarcação),
  AGENDADA → CANCELADA, AGENDADA → REALIZADA.
- **FR-014**: Quem cancelou e qual médico registrou o atendimento MUST ser registrados como
  referência (ao usuário e ao médico), como a F2 FR-012 registra quem criou.
- **FR-015**: Toda edição de consulta existente MUST informar a versão que pretende alterar; sem
  ela, a edição MUST ser recusada.

### Key Entities

- **Consulta**: a de F2, com ciclo de vida: motivo do cancelamento, quem cancelou e versão que
  muda a cada alteração.
- **Atendimento**: registro clínico da consulta que aconteceu — observações, médico que as
  registrou e instante. No máximo um por consulta, criado junto da marcação de REALIZADA. É a
  única escrita exclusiva do MÉDICO (ADR-014).
- **Status da consulta**: AGENDADA, CANCELADA, REALIZADA, com as transições de FR-013.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 100% dos critérios de aceite têm teste automatizado nomeado com o código do critério.
- **SC-002**: 100% das transições proibidas são recusadas sem alterar a base.
- **SC-003**: Em edição concorrente, a alteração perdida é sempre a segunda, e falha de forma
  explícita.
- **SC-004**: Toda alteração aceita tem exatamente um anúncio do tipo correto; toda recusada,
  nenhum.
- **SC-005**: A distinção entre MÉDICO e ENFERMEIRO no atendimento é testada nos dois perfis.

## Assumptions

- Interpretação das permissões conforme ADR-011, declarada no README.
- CANCELADA é estado final; reagendar é criar uma consulta nova.
- Observação clínica é escrita uma vez; correção posterior fora do escopo.
- Conflito de versão é devolvido ao cliente, que relê e tenta de novo.

## Out of Scope

- Correção e trilha de alterações das observações clínicas.
- Reativação de consulta cancelada.
- Envio de e-mail (F4) e atualização da cópia de leitura (F5).

## Dependencies

- F1 (perfil e autoria) e F2 (consulta e regras RN1 e RN2).
- Contrato REST (rotas, versão e códigos de erro):
  [roadmap, seção Contratos](../../docs/roadmap.md#contratos) e ADR-005.
- Consumidores dos anúncios: F4 e F5.

## Rastreabilidade com o enunciado

Trechos do [enunciado](../../docs/desafio/) atendidos por esta funcionalidade:

| Trecho | Requisitos e critérios |
| --- | --- |
| §2 — "médicos e enfermeiros poderão [...] modificar consultas existentes" | FR-001, FR-002, FR-005 · CA1–CA5, CA10, CA11 |
| §1 — "Médicos: podem visualizar e editar o histórico de consultas" | FR-003, FR-007 · CA6–CA9 (leitura do ADR-011) |
| §1 — "Pacientes: podem visualizar apenas as suas consultas" (e não editam) | FR-004 · CA8, CA12 |
| §3 — "Serviço de Agendamento: responsável pela [...] edição das consultas" | FR-006, FR-008, FR-009, FR-013, FR-015 · CA13–CA17 |
| §4 — "deve enviar uma mensagem [...] quando uma consulta for [...] editada" | FR-010, FR-011 |

## Referências

Índice completo em [`docs/referencias`](../../docs/referencias/README.md).

- Decisões: [ADR-002](../../docs/adr/ADR-002-arquitetura-limpa-no-agendamento.md), [ADR-005](../../docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) (`ETag` e `If-Match`), [ADR-009](../../docs/adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md), [ADR-011](../../docs/adr/ADR-011-interpretacao-das-permissoes.md) ("editar o histórico" = registrar o atendimento), [ADR-014](../../docs/adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) (atendimento em tabela própria).
- Fase 1, Spring MVC: [Aula 3](../../docs/referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-03-introducao-as-apis-restful.pdf) (p. 6–10: métodos e códigos HTTP); [Aula 5](../../docs/referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-05-boas-praticas-e-manutencao.pdf) (p. 4–8: documentação e versionamento da API).
- Fase 2, Clean Architecture: [Aula 3](../../docs/referencias/aulas/fase-2/04-arquiteturas-modernas-clean-architecture/aula-03-a-camada-entidades.pdf) (p. 5–12: transições de estado na entidade, casos de uso).
- Fase 2, Spring Data: [Aula 3](../../docs/referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-03-integracao-com-sql-mysql.pdf) (p. 10: transações).
- Fase 3, Segurança: [Aula 1](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (p. 19–29: autorização por papel).
- Normas: [RFC 9110](../../docs/referencias/normas/rfc9110.txt) (`ETag`, `If-Match`, 412), [RFC 6585](../../docs/referencias/normas/rfc6585.txt) (428), [RFC 9457](../../docs/referencias/normas/rfc9457.txt).
