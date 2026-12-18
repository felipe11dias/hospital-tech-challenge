# Feature Specification: F5 — Histórico do paciente via GraphQL

**Feature Branch**: `005-historico-graphql`

**Created**: 2026-12-16 · **Constituição**: 2.0.0

**Status**: Aprovada para planejamento (`/speckit-plan`)

**Serviço**: `historico-service` — o "serviço opcional" do enunciado, construído em arquitetura em
camadas (ADR-003), exposto só por GraphQL de leitura (ADR-005) e alimentado por anúncios como modelo de
leitura com banco próprio (ADR-008). Recebe os anúncios por um canal que preserva a ordem por
consulta e permite reler o passado (Kafka, ADR-006).

**Input**: User description: "Consultas flexíveis sobre o histórico médico: listar todos os
atendimentos de um paciente, apenas os futuros ou apenas os passados, com paginação. Médico e
enfermeiro consultam qualquer paciente; o paciente vê apenas as próprias consultas, e a
identificação do paciente vem do token. O histórico é mantido por um serviço próprio, que se
atualiza a partir dos anúncios do agendamento e não aceita escrita pela API."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Profissional consulta o histórico de um paciente (Priority: P1)

Um médico ou enfermeiro pede o histórico de um paciente e escolhe o que quer ver: tudo, só o que
vai acontecer ou só o que já aconteceu. Recebe a lista paginada com data, hora, status, médico,
motivo e observações clínicas.

**Why this priority**: é o requisito de GraphQL do enunciado ("listar todos os atendimentos de um
paciente ou apenas as futuras") e a razão de existir do serviço.

**Independent Test**: popular o histórico de um paciente com consultas passadas e futuras e
verificar, em três chamadas, que cada filtro devolve exatamente o subconjunto esperado.

**Acceptance Scenarios**:

1. **CA1** — **Given** um paciente com 3 consultas passadas e 2 futuras, **When** um MÉDICO pede
   o histórico só das futuras, **Then** recebe exatamente as 2, da mais próxima para a mais
   distante.
2. **CA2** — **Given** o mesmo paciente, **When** pede só as passadas, **Then** recebe exatamente
   as 3, da mais recente para a mais antiga.
3. **CA3** — **Given** o mesmo paciente, **When** pede sem filtro de período, **Then** recebe as 5,
   da mais recente para a mais antiga.
4. **CA4** — **Given** um ENFERMEIRO autenticado, **When** pede o histórico de qualquer paciente,
   **Then** a consulta é permitida.
5. **CA5** — **Given** um paciente com 50 consultas e página de tamanho 20, **When** pede a
   primeira página, **Then** recebe 20 itens, total 50, o número da página e a indicação de que
   há próxima.

---

### User Story 2 - Paciente vê apenas o próprio histórico (Priority: P1)

Um paciente consulta as suas consultas e recebe só as dele. Se pedir o histórico de outra
pessoa, é recusado.

**Why this priority**: é a regra de privacidade mais crítica; uma falha expõe dado clínico de
terceiro.

**Independent Test**: autenticar um paciente, pedir as próprias consultas (sucesso) e o histórico
de outra identificação (recusa).

**Acceptance Scenarios**:

1. **CA6** — **Given** um PACIENTE autenticado, **When** pede as próprias consultas, **Then**
   recebe apenas as vinculadas à identificação de paciente do seu token.
2. **CA7** — **Given** um PACIENTE autenticado, **When** pede o histórico de outro paciente,
   **Then** recebe recusa por falta de autorização e nenhum dado do outro.
3. **CA8** — **Given** um PACIENTE autenticado, **When** pede o histórico com a própria
   identificação, **Then** a consulta é permitida.
4. **CA9** — **Given** nenhuma credencial, **When** qualquer consulta de histórico é feita,
   **Then** recebe recusa por falta de autenticação.

---

### User Story 3 - Histórico acompanha o agendamento sozinho (Priority: P1)

O histórico se atualiza reagindo aos anúncios: consulta agendada aparece, remarcada aparece com a
nova data, cancelada ou realizada aparece com o novo status e, se realizada, com as observações
do médico. Ninguém copia dados à mão, e o histórico não pergunta nada ao agendamento.

**Why this priority**: sem isso o histórico fica vazio e as User Stories 1 e 2 não têm o que
mostrar.

**Independent Test**: entregar a sequência de anúncios de uma consulta (agendada, reagendada,
realizada) e verificar uma única linha com o último estado.

**Acceptance Scenarios**:

1. **CA10** — **Given** um anúncio de consulta agendada, **When** é processado, **Then** a
   consulta aparece no histórico do paciente com status AGENDADA.
2. **CA11** — **Given** um anúncio de consulta reagendada, **When** é processado, **Then** a mesma
   consulta aparece com a nova data — não como uma segunda consulta.
3. **CA12** — **Given** um anúncio de versão menor que a já registrada, **When** é processado,
   **Then** é descartado: dado antigo não sobrescreve dado novo.
4. **CA13** — **Given** o mesmo anúncio entregue duas vezes, **When** é processado, **Then** há
   uma única linha para a consulta.
5. **CA14** — **Given** um anúncio de consulta cancelada, **When** é processado, **Then** a
   consulta aparece com status CANCELADA e o motivo do cancelamento.
6. **CA15** — **Given** um anúncio de consulta realizada, **When** é processado, **Then** a
   consulta aparece com status REALIZADA e as observações clínicas do médico.
7. **CA17** — **Given** o banco do histórico apagado, **When** o serviço relê os anúncios desde o
   início, **Then** o histórico volta ao mesmo estado de antes, com uma linha por consulta.

---

### User Story 4 - Lista grande não degrada o banco (Priority: P3)

Pedir um campo relacionado (o médico) para uma lista grande não multiplica as consultas ao banco
pelo número de itens.

**Why this priority**: boa prática de GraphQL (problema N+1, Fase 3, GraphQL, Aula 4, p. 6), mas não bloqueia
a entrega funcional.

**Independent Test**: pedir 50 atendimentos com o nome do médico e contar as consultas ao banco.

**Acceptance Scenarios**:

1. **CA16** — **Given** uma lista de 50 atendimentos pedindo o médico, **When** executada,
   **Then** o banco recebe no máximo 2 consultas, não 51.

### Edge Cases

- Paciente sem consultas: lista vazia com total 0, não erro.
- Consulta exatamente no instante atual: conta como passada ("futuras" é estritamente depois de
  agora).
- Identificação de paciente inexistente: lista vazia, sem revelar se o paciente existe.
- Página além do fim: lista vazia, total correto, sem próxima página.
- Tamanho de página 0, negativo ou acima de 100: erro de requisição inválida.
- Token de PACIENTE sem identificação de paciente: recusa por falta de autorização, não lista
  vazia.
- Consulta cancelada continua no histórico — histórico não apaga fatos.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O sistema MUST permitir consultar o histórico de um paciente filtrando por período:
  todos, apenas futuros ou apenas passados.
- **FR-002**: O resultado MUST ser paginado, com itens, total, número da página e existência de
  próxima página.
- **FR-003**: A ordem MUST ser da mais próxima para a mais distante no filtro "futuros" e da mais
  recente para a mais antiga nos outros dois.
- **FR-004**: Cada item MUST trazer identificação da consulta, data e hora, status, médico,
  motivo, observações clínicas (quando realizada), motivo do cancelamento (quando cancelada) e o
  nome de quem registrou a consulta.
- **FR-005**: MEDICO e ENFERMEIRO MUST poder consultar o histórico de qualquer paciente.
- **FR-006**: PACIENTE MUST poder consultar só o histórico da identificação de paciente do seu
  token, recebendo recusa por falta de autorização para qualquer outra.
- **FR-007**: A identificação de paciente usada na decisão de acesso do PACIENTE MUST ser lida do
  token e MUST NOT ser aceita de argumento do cliente.
- **FR-008**: O sistema MUST oferecer a consulta "minhas consultas" ao PACIENTE, sem
  identificação de paciente como argumento.
- **FR-009**: O sistema MUST recusar, por falta de autenticação, toda consulta sem token válido.
- **FR-010**: O histórico MUST manter cópia de leitura própria, atualizada só pelos anúncios do
  agendamento, sem chamar o agendamento e sem ler o banco dele.
- **FR-011**: A atualização MUST ser por inserção ou atualização pela identificação da consulta —
  uma única linha por consulta, qualquer que seja o número de anúncios.
- **FR-012**: O sistema MUST descartar anúncio de versão menor ou igual à já registrada, para
  tolerar chegada fora de ordem e entrega repetida.
- **FR-013**: O sistema MUST verificar o token só com a chave pública, sem acessar o cadastro de
  usuários do agendamento.
- **FR-014**: Campos relacionados pedidos para uma lista MUST ser resolvidos em lote, de modo que
  o número de consultas ao banco não cresça com o número de itens.
- **FR-015**: Erros MUST ser devolvidos com código padronizado (requisição inválida, proibido, não
  encontrado) e sem rastro de pilha.
- **FR-016**: A API do histórico MUST oferecer apenas consultas de leitura; nenhuma operação de
  escrita é exposta, e as observações clínicas só chegam pelo anúncio de consulta realizada.
- **FR-017**: A cópia de leitura MUST poder ser reconstruída inteiramente relendo os anúncios
  desde o início, sem ajuda do agendamento, chegando ao mesmo estado de antes.

### Key Entities

- **Consulta do histórico**: cópia de leitura de uma consulta, otimizada para exibição —
  identificação, paciente, médico, data e hora, status, motivo, observações clínicas, motivo do
  cancelamento, nome de quem registrou e versão do último anúncio aplicado.
- **Paciente do histórico**: identificação e nome, alimentados pelos anúncios.
- **Médico do histórico**: identificação, nome e especialidade; é o relacionamento que FR-014
  resolve em lote.
- **Período**: TODAS, FUTURAS, PASSADAS.
- **Página de histórico**: itens, total, página atual e existência de próxima.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: "Apenas futuras" devolve exatamente as consultas posteriores ao instante da
  consulta, em 100% dos casos de teste.
- **SC-002**: Em 100% das tentativas de um paciente ler histórico alheio, o acesso é recusado e
  nenhum dado do outro é devolvido.
- **SC-003**: Após a sequência completa de anúncios de uma consulta, há exatamente 1 linha para
  ela, com o estado do anúncio de maior versão.
- **SC-004**: Uma lista de 50 itens com campo relacionado gera no máximo 2 consultas ao banco.
- **SC-005**: 100% dos critérios de aceite têm teste automatizado nomeado com o código do
  critério, e todos passam.
- **SC-006**: Uma consulta filtrada responde em menos de 1 segundo para um paciente com até 500
  atendimentos.

## Assumptions

- Consistência eventual: logo após agendar, o histórico pode levar instantes para refletir a
  consulta; isso é documentado no README.
- Padrões: página 20, período TODAS no histórico por paciente e FUTURAS em "minhas consultas".
- O histórico não apaga nem anonimiza registros; retenção e expurgo fora do escopo.
- Sem busca textual nem filtros além dos três períodos.
- A consulta de uma única consulta recém-escrita, para edição, é do agendamento (F2 FR-011), não
  daqui.

## Out of Scope

- Escrita pela API (mutações), inclusive de observações clínicas: são do agendamento (F3).
- Exportação, impressão, busca textual, retenção e anonimização.

## Dependencies

- F1: chave pública e significado dos perfis e da identificação de paciente no token.
- Anúncios de F2 e F3, que precisam carregar observações e motivo de cancelamento (F3 FR-010).
- Esquema GraphQL (nomes das consultas, do período e dos campos):
  [roadmap, seção Contratos](../../docs/roadmap.md#contratos).

## Rastreabilidade com o enunciado

Trechos do [enunciado](../../docs/desafio/) atendidos por esta funcionalidade:

| Trecho | Requisitos e critérios |
| --- | --- |
| §2 — "listar todos os atendimentos de um paciente ou apenas as futuras" | FR-001 a FR-004 |
| §1 — "Médicos [...] visualizar" e "Enfermeiros [...] acessar o histórico" | FR-005 |
| §1 — "Pacientes: podem visualizar apenas as suas consultas" | FR-006 a FR-008 |
| §3 — "Serviço de histórico (opcional): armazena o histórico de consultas e disponibiliza dados via GraphQL" | FR-010 a FR-012, FR-016, FR-017 |

## Referências

Índice completo em [`docs/referencias`](../../docs/referencias/README.md).

- Decisões: [ADR-003](../../docs/adr/ADR-003-camadas-no-historico.md) (camadas), [ADR-005](../../docs/adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) (GraphQL só aqui), [ADR-006](../../docs/adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) (Kafka), [ADR-008](../../docs/adr/ADR-008-historico-como-modelo-de-leitura.md) (modelo de leitura), [ADR-010](../../docs/adr/ADR-010-consumidores-idempotentes.md) (idempotência por versão).
- Fase 3, GraphQL: [Aula 3](../../docs/referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-03-introducao-ao-graphql.pdf) (p. 5–9: queries e *overfetching*); [Aula 4](../../docs/referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-04-construindo-apis-com-graphql.pdf) (p. 5: resolvers leves; p. 6: DataLoader contra N+1).
- Fase 3, Mensageria: [Aula 2](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-02-introducao-ao-kafka.pdf) (p. 8: *consumer groups*); [Aula 3](../../docs/referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (p. 5: ordem na partição; p. 6: retomada pelo offset).
- Fase 2: [Spring Data, Aula 6](../../docs/referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf) (p. 7–9: consistência eventual); [Modelagem, Aula 2](../../docs/referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf) (p. 5–6: desnormalização).
- Fase 3, Segurança: [Aula 2](../../docs/referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-02-autenticacao-e-autorizacao.pdf) (p. 7–8: verificação com a chave pública).
- Projeto de referência: [`postech-restaurantes-app/fase-01/camadas`](../../docs/referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/) — controller, service e repository.
