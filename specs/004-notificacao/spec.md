# Feature Specification: F4 — Notificar o paciente

**Feature Branch**: `004-notificacao`

**Created**: 2026-12-16 · **Constituição**: 2.0.0

**Status**: Aprovada para planejamento (`/speckit-plan`)

**Serviço**: `notification-service` — sem API de negócio, só consome anúncios (ADR-001).
Organizado em camadas (ADR-004), com banco próprio de documentos (ADR-015).

**Input**: User description: "Ao criar ou editar uma consulta, o paciente recebe uma confirmação
imediata por e-mail. Além disso, um lembrete automático é enviado 24 horas antes da consulta. O
serviço de notificações reage aos anúncios do agendamento, sem que o agendamento saiba que ele
existe, e aguenta receber o mesmo anúncio duas vezes sem mandar dois e-mails."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Paciente recebe confirmação imediata (Priority: P1)

Assim que uma consulta é agendada, o paciente recebe um e-mail de confirmação com a data, a hora
e o nome do médico. O mesmo acontece quando a consulta é remarcada.

**Why this priority**: é o requisito 4 do enunciado ("o serviço de notificações processa essa
mensagem e envia um lembrete ao paciente") e a prova visível da comunicação assíncrona.

**Independent Test**: agendar uma consulta e verificar, na caixa de entrada de teste, o e-mail
para o endereço do paciente com os dados da consulta.

**Acceptance Scenarios**:

1. **CA1** — **Given** um anúncio de "consulta agendada", **When** o serviço de notificações o
   processa, **Then** um e-mail de confirmação é enviado ao endereço do paciente, com data, hora
   e nome do médico, e um lembrete é agendado para 24 horas antes da consulta.
2. **CA2** — **Given** um anúncio de "consulta reagendada" com nova data, **When** é processado,
   **Then** um e-mail de alteração é enviado e o lembrete pendente é recalculado para 24 horas
   antes da nova data.
3. **CA3** — **Given** um anúncio de "consulta cancelada", **When** é processado, **Then** o
   lembrete pendente daquela consulta é cancelado e um aviso de cancelamento é enviado.

---

### User Story 2 - Lembrete automático 24 horas antes (Priority: P1)

O paciente recebe um lembrete 24 horas antes do horário marcado, sem que ninguém precise
disparar nada.

**Why this priority**: é o objetivo de negócio do enunciado — "garantir a presença dos pacientes
nas consultas".

**Independent Test**: criar uma consulta cujo instante de lembrete já esteja vencido e verificar
que o lembrete sai no próximo ciclo de verificação, uma única vez.

**Acceptance Scenarios**:

1. **CA4** — **Given** um lembrete pendente cujo instante de envio já passou, **When** o ciclo de
   verificação roda, **Then** o lembrete é enviado e marcado como enviado.
2. **CA5** — **Given** um lembrete já enviado, **When** o ciclo roda de novo, **Then** ele não é
   reenviado.
3. **CA6** — **Given** uma consulta marcada para dentro de menos de 24 horas, **When** o anúncio
   é processado, **Then** o lembrete é agendado para envio imediato, não para um instante
   passado que nunca dispararia.
4. **CA7** — **Given** um lembrete cuja consulta foi cancelada, **When** o ciclo roda, **Then**
   ele não é enviado.

---

### User Story 3 - Entrega repetida não gera e-mail repetido (Priority: P1)

O canal de mensagens pode entregar o mesmo anúncio mais de uma vez. O paciente não pode receber
dois e-mails por causa disso.

**Why this priority**: entrega "pelo menos uma vez" é característica do canal escolhido
(ADR-006); sem tratamento, o sistema manda spam ao paciente.

**Independent Test**: entregar duas vezes o mesmo anúncio e verificar um único e-mail e um único
lembrete.

**Acceptance Scenarios**:

1. **CA8** — **Given** um anúncio cujo identificador já foi processado, **When** é entregue de
   novo, **Then** é ignorado: nenhum e-mail adicional e nenhum lembrete duplicado.
2. **CA9** — **Given** dois anúncios distintos da mesma consulta (agendada e reagendada), **When**
   ambos são processados, **Then** ambos produzem efeito, porque têm identificadores diferentes.

---

### User Story 4 - Falha de notificação não derruba o agendamento (Priority: P2)

Com o serviço de notificações fora do ar, o hospital continua agendando. Os anúncios esperam e
são processados quando ele volta. Anúncio que não pode ser processado vai para uma área de
mensagens com problema, sem travar a fila.

**Why this priority**: é o ganho de desacoplamento que justifica a comunicação assíncrona;
demonstrável parando e religando o serviço.

**Independent Test**: parar o serviço, agendar, religar e ver os e-mails chegarem; entregar uma
mensagem malformada e vê-la na área de mensagens com problema.

**Acceptance Scenarios**:

1. **CA10** — **Given** o serviço de notificações parado, **When** consultas são agendadas,
   **Then** o agendamento responde normalmente e os anúncios ficam retidos.
2. **CA11** — **Given** anúncios retidos, **When** o serviço volta, **Then** todos são
   processados e os e-mails enviados.
3. **CA12** — **Given** uma mensagem malformada, **When** é entregue, **Then** após o número
   máximo de tentativas ela vai para a área de mensagens com problema e a fila principal segue
   processando.
4. **CA13** — **Given** uma falha temporária no envio, **When** o processamento é tentado,
   **Then** há até 3 tentativas com espera crescente antes de desistir.
5. **CA14** — **Given** o servidor de e-mail indisponível, **When** um lembrete vence, **Then** ele
   permanece pendente, com a tentativa e o motivo registrados, e é enviado quando o servidor
   volta, sem que o serviço pare.

### Edge Cases

- Paciente sem e-mail: a notificação é gravada como "sem destinatário", o anúncio é marcado como
  processado e nada vai para a área de mensagens com problema.
- Reagendamento chega antes do agendamento: o lembrete nasce do reagendamento; o agendamento, de
  versão menor, não rebaixa os dados.
- Duas remarcações em sequência: vale a de maior versão; há um só lembrete pendente por consulta.
- Anúncio de "consulta realizada": marcado como processado, sem e-mail nem lembrete.
- Ciclo de verificação sem lembrete vencido: nada é enviado e nada é registrado como erro.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O serviço de notificações MUST reagir aos anúncios de consulta agendada,
  reagendada, cancelada e realizada, recebidos pelo canal de mensagens das notificações (ADR-006),
  sem que o agendamento o conheça ou dependa dele.
- **FR-002**: Ao processar anúncio de consulta agendada ou reagendada, o sistema MUST gravar uma
  notificação de confirmação (ou de alteração) — destinada ao endereço do paciente, com data,
  hora e nome do médico — e enviá-la. A gravação MUST acontecer antes do envio, para que o aviso
  imediato tenha as mesmas garantias de reenvio e de registro de falha que o lembrete.
- **FR-003**: Ao processar anúncio de consulta agendada ou reagendada, o sistema MUST manter
  exatamente uma notificação pendente **do tipo lembrete** por consulta, com instante de envio
  24 horas antes da consulta.
- **FR-004**: Quando a consulta estiver a menos de 24 horas, o instante de envio do lembrete
  MUST ser o momento atual.
- **FR-005**: Ao processar anúncio de consulta cancelada, o sistema MUST cancelar o lembrete
  pendente daquela consulta e gravar uma notificação de cancelamento para o paciente.
- **FR-006**: O sistema MUST verificar a cada minuto as notificações pendentes com instante
  vencido e enviá-las, marcando cada uma como enviada após o envio.
- **FR-007**: Cada notificação MUST ser enviada no máximo uma vez, qualquer que seja o tipo; a
  notificação MUST ser reservada antes do envio, de modo que dois ciclos não a enviem ambos.
- **FR-008**: O sistema MUST ignorar anúncio cujo identificador já foi processado, registrando de
  forma durável os identificadores processados (ADR-010).
- **FR-009**: O sistema MUST tentar o processamento de uma mensagem até 3 vezes, com espera
  crescente, antes de desistir.
- **FR-010**: Mensagem que esgote as tentativas ou seja malformada MUST ser desviada para a fila
  de mensagens mortas, sem voltar à fila principal e sem bloquear as demais.
- **FR-011**: A indisponibilidade do serviço de notificações MUST NOT afetar o agendamento; os
  anúncios MUST ficar retidos de forma durável até serem processados.
- **FR-012**: A indisponibilidade do servidor de e-mail MUST NOT derrubar o serviço: a
  notificação permanece pendente, com a contagem de tentativas e o motivo da última falha, e é
  tentada de novo depois.
- **FR-013**: Sem endereço de e-mail do paciente, o sistema MUST gravar a notificação como "sem
  destinatário", com o motivo, e marcar o anúncio como processado, sem tratá-lo como falha.
- **FR-014**: Anúncios de consulta realizada MUST ser marcados como processados sem gerar e-mail
  nem lembrete.

### Key Entities

- **Notificação**: intenção de avisar um paciente sobre uma consulta. Tipo (confirmação,
  alteração, cancelamento, lembrete de 24 horas), canal, destinatário, instante de envio, status
  (PENDENTE, ENVIANDO, ENVIADA, CANCELADA, SEM_DESTINATARIO, FALHA), tentativas e motivo da
  última falha. ENVIANDO é a reserva que impede envio duplo (FR-007). No máximo uma notificação
  PENDENTE do tipo lembrete por consulta; os outros tipos não têm essa restrição.
- **Anúncio processado**: registro durável de que um anúncio, identificado unicamente, já teve
  efeito.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Agendar uma consulta resulta em e-mail visível na caixa de entrada de teste em menos
  de 10 segundos, sem ação manual.
- **SC-002**: O mesmo anúncio entregue duas vezes resulta em exatamente 1 e-mail e 1 lembrete.
- **SC-003**: Com o serviço de notificações parado, 100% dos agendamentos continuam aceitos; ao
  religar, 100% dos e-mails pendentes são enviados.
- **SC-004**: 100% das mensagens malformadas terminam na fila de mensagens mortas, e a fila
  principal nunca para por causa delas.
- **SC-005**: Nenhum lembrete é enviado mais de uma vez, por contagem de envios por consulta.
- **SC-006**: 100% dos critérios de aceite têm teste automatizado nomeado com o código do
  critério, e todos passam.

## Assumptions

- Lembrete 24 horas antes, verificado a cada minuto; o enunciado pede só "lembretes automáticos".
- Canal único: e-mail em texto simples, demonstrado contra um servidor SMTP de teste com caixa de
  entrada web (Mailpit). SMS, push, HTML e idiomas fora do escopo.
- O serviço não consulta o agendamento: tudo de que precisa vem no anúncio (F2 FR-009).
- Os dados do serviço são documentos sem relação entre si, por isso o banco próprio é de
  documentos (ADR-015).
- Uma instância por vez; a reserva de FR-007 já protege o envio se houver mais de uma.

## Out of Scope

- Preferências de canal e horário, descadastramento e confirmação de presença pelo e-mail.
- Painel de envios (a visibilidade da fila de mensagens mortas é F6).

## Dependencies

- Anúncios de F2 e F3, no formato do [roadmap, seção Contratos](../../docs/roadmap.md#contratos).
- O agendamento MUST NOT depender deste serviço em nenhuma direção.

## Rastreabilidade com o enunciado

Trechos do [enunciado](../../docs/desafio/) atendidos por esta funcionalidade:

| Trecho | Requisitos e critérios |
| --- | --- |
| §3 — "Serviço de notificações: envia lembretes automáticos aos pacientes sobre consultas futuras" | FR-003 a FR-007 · lembrete de 24 h |
| §4 — "O serviço de notificações processa essa mensagem e envia um lembrete ao paciente" | FR-001, FR-002, FR-013, FR-014 |
| §4 — "utilizar uma dessas ferramentas para gerenciar a comunicação assíncrona" | FR-008 a FR-011 (RabbitMQ, ADR-006) |
| Objetivo — "escalável, seguro [...] comunicação entre serviços" | FR-011, FR-012 (falha isolada) |

## Referências

Índice completo em [`docs/referencias`](../../docs/referencias/README.md).

- Decisões: [ADR-004](../../docs/adr/ADR-004-camadas-no-notificacoes.md) (camadas), [ADR-006](../../docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (RabbitMQ para as notificações), [ADR-010](../../docs/adr/ADR-010-consumidores-idempotentes.md) (idempotência), [ADR-014](../../docs/adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) (notificação tipada), [ADR-015](../../docs/adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) (MongoDB).
- Fase 3, Mensageria: [Aula 1](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf) (p. 5–9); [Aula 4](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-04-introducao-ao-rabbitmq.pdf) (p. 5–8: exchanges e filas duráveis); [Aula 5](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) (p. 8: ack e rejeição; p. 9: DLQ).
- Fase 3, Resiliência: [Aula 2](../../docs/referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-02-padroes-de-resiliencia.pdf) (p. 7: circuit breaker; p. 10: timeout; p. 12: combinação); [Aula 3](../../docs/referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-03-implementacao-de-resiliencia-em-java.pdf) (p. 6–13: Resilience4j).
- Fase 2: [Modelagem, Aula 4](../../docs/referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-04-modelagem-para-nosql.pdf) (p. 4–7: documentos); [Spring Data, Aula 4](../../docs/referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf) (p. 8–15: MongoDB, índices).
- Modelo de dados: [`notificacao-mongodb.md`](../../docs/db/notificacao-mongodb.md).
