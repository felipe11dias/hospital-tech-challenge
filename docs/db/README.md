# Modelagem do banco de dados

Modelo de dados do sistema hospitalar, em quatro versões que acompanham as sprints. Cada versão
tem um arquivo `.dbml` (abre no [dbdiagram.io](https://dbdiagram.io/d)) e uma imagem gerada a
partir dele.

**São duas tecnologias.** O agendamento e o histórico são PostgreSQL; o de notificações é
MongoDB ([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)). O `.dbml` é notação
relacional e desenha as coleções do MongoDB como caixas só para que elas apareçam na figura dos
três serviços — o schema real daquele banco está em
[`notificacao-mongodb.md`](notificacao-mongodb.md), e é ele que vale.

> **Esta pasta é desenho, não implementação.** Nenhuma migração é escrita aqui — nem Flyway nos
> bancos relacionais, nem changelog Mongock no MongoDB: pelo Princípio I da
> [constituição](../../.specify/memory/constitution.md), o código de produção da F1 só nasce
> depois de `specs/001-autenticacao/plan.md` e `tasks.md`. O que está aqui é o insumo desse
> plano — o desenho que a migração vai executar.

| Versão | Escopo | Sprint | Arquivo | Imagem |
| --- | --- | --- | --- | --- |
| v1 | Identidade e cadastros (F1) | 1 | [`v1-identidade-e-cadastros.dbml`](v1-identidade-e-cadastros.dbml) | [SVG](images/v1-identidade-e-cadastros.svg) |
| v2 | \+ agendamento e ciclo de vida (F2, F3) | 2 | [`v2-agendamento.dbml`](v2-agendamento.dbml) | [SVG](images/v2-agendamento.svg) |
| v3 | \+ notificação ao paciente (F4) · MongoDB | 3 | [`v3-notificacao.dbml`](v3-notificacao.dbml) + [`notificacao-mongodb.md`](notificacao-mongodb.md) | [SVG](images/v3-notificacao.svg) |
| v4 | \+ histórico via GraphQL (F5) — **modelo final** | 4 | [`v4-modelo-final.dbml`](v4-modelo-final.dbml) | [SVG](images/v4-modelo-final.svg) |

Cada arquivo é completo e independente: `v2` contém tudo de `v1`, e assim por diante. As quatro
versões continuam versionadas depois que o modelo final existir — elas mostram em que sprint cada
tabela entra, que é o que as migrações vão reproduzir, uma por sprint.

---

## O que a conferência do rascunho corrigiu

Antes de fechar o desenho, um primeiro rascunho do modelo, de três versões, foi conferido contra
as specs. Vale registrar o que ele não atendia, porque quatro das cinco correções não são questão
de gosto: são defeitos verificáveis contra um requisito.

| # | Defeito | Onde se prova | Correção |
| --- | --- | --- | --- |
| D1 | `appointment_history.notes` **não tinha fonte**. O anúncio publicado não carregava as observações clínicas, e a F5 FR-010 proíbe o histórico de consultar o agendamento. A coluna era impreenchível | F5 FR-004 × FR-010 | O anúncio passa a carregar `notes` (F3 FR-010) |
| D2 | O **e-mail de confirmação não tinha tabela**. Existia só `lembrete`, para o aviso de 24 h. Sem linha, as garantias de FR-007, FR-012 e FR-013 não alcançavam a confirmação — e a FR-013 não tinha onde escrever o motivo | F4 FR-002, FR-012, FR-013 | `lembrete` → `notification`, com `type` ([ADR-014](../adr/ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md)) |
| D3 | O **enfermeiro não existia no modelo**. O enunciado nomeia três tipos de usuário; havia cadastro para dois. "Enfermeiros podem registrar consultas" não deixava rastro: a autoria era `created_by varchar(60)`, um login copiado | Enunciado §1; F2 FR-012 | Tabela `nurse` e autoria por chave estrangeira ([ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md)) |
| D4 | A **F5 FR-014 (resolução em lote) não tinha objeto**. O histórico era uma tabela plana, sem nenhuma relação — não havia o que um DataLoader agrupasse | F5 FR-014 | `patient_history` e `doctor_history` |
| D5 | O **requisito 4 do enunciado não tinha suporte estrutural**. O banco de notificações registrava o que consumiu; o do agendamento não registrava o que publicou. Entre o commit e o `publish` o evento se perdia em silêncio | Enunciado §4; Princípio V | `published_event`, a caixa de saída ([ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md)) |

O quinto item — paciente com CPF, data de nascimento e telefone, médico com CRM, enfermeiro com
COREN — é o único que não corrige um defeito: é escopo. O enunciado abre falando em
"gerenciamento do histórico de pacientes", e um paciente identificado só por nome e e-mail não
sustenta a frase.

---

## v1 — Identidade e cadastros

![Modelo de dados v1: identidade e cadastros](images/v1-identidade-e-cadastros.svg)

Seis tabelas no banco `scheduling`, todas da F1: `role`, `user_account`, `user_role`,
`patient`, `doctor` e `nurse`.

### A divisão por papel, como no projeto de referência

A estrutura de perfis segue o
[postech-restaurantes-app](https://github.com/felipe11dias/postech-restaurantes-app/tree/main/fase-01/camadas/restaurantes):
em vez de uma coluna `role` com um enum dentro de `user_account`, existem uma **tabela de papéis** e
uma **tabela associativa**.

| Referência (restaurantes) | Aqui (hospital) | O que muda |
| --- | --- | --- |
| `users` | `user_account` | Nome em inglês (ADR-018), com sufixo porque `user` é palavra reservada no PostgreSQL; sem `email` e sem `name` |
| `roles` | `role` | Mesma ideia, mesmos papéis em `ROLE_*`; três linhas por carga inicial |
| `user_roles` | `user_role` | Mesma PK composta e mesmo `ON DELETE CASCADE`, **mais** um índice único em `user_id` |
| `addresses` | — | Fora do escopo: o enunciado não pede endereço |
| — | `patient`, `doctor`, `nurse` | Novas: o domínio hospitalar tem pessoas, e o enunciado nomeia três tipos |
| `id UUID` + `gen_random_uuid()` | igual | A referência chegou nisso na migração V6; aqui já nasce assim |
| `created_at`, `last_updated_at`, `created_by`, `last_updated_by` | iguais | Auditoria em inglês, como na referência |

**Por que manter a tabela associativa se a F1 FR-001 diz que o perfil é único?** Porque a regra
é do escopo, não do domínio. Um hospital real tem um médico que também é paciente. Modelar com
enum em `user_account` fecharia a porta no schema, e abrir depois custaria migrar dados; modelar com
tabela associativa deixa a porta encostada, e fechá-la custa um índice:

```sql
CREATE UNIQUE INDEX uk_user_role_user ON user_role (user_id);
```

Apagar essa linha é o dia em que acúmulo de papéis for aceito. Nenhuma tabela muda.
A decisão está em [ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md).

### `ROLE_` no banco, sem prefixo no token

`role.name` guarda `ROLE_DOCTOR`, `ROLE_NURSE`, `ROLE_PATIENT` — a string de
*authority* do Spring Security, igual à referência. O `UserDetailsService` lê a coluna e
devolve a `GrantedAuthority` sem conversão, e `hasRole('DOCTOR')` funciona.

O claim `roles` do JWT, porém, carrega o nome **sem** o prefixo (`roles: ["DOCTOR"]`), porque é
isso que o roadmap e o [ADR-007](../adr/ADR-007-jwt-rs256-emitido-pelo-agendamento.md)
fixam como contrato externo. A remoção acontece na emissão do token e a recolocação no
conversor de authorities do Resource Server. É uma linha de cada lado — e é a espécie de
detalhe que vira bug silencioso de autorização se não estiver escrito em algum lugar.

### Três tipos de usuário, três cadastros

`patient`, `doctor` e `nurse` existem **independentemente** de `user_account`: um enfermeiro
agenda consulta para paciente que nunca fez login, e um médico pode ter agenda sem ter acesso ao
sistema. Por isso o vínculo fica em `user_account`, que é o lado que sabe de quem ele é — e é
**exatamente um** (F1 FR-013):

```sql
ALTER TABLE user_account ADD CONSTRAINT ck_user_account_one_person
    CHECK (num_nonnulls(patient_id, doctor_id, nurse_id) = 1);
```

Os três vínculos são **únicos**: dois logins não apontam para o mesmo cadastro.

`user_account` não tem `name` nem `email`, de propósito — e aqui o modelo se afasta da referência. O
nome vem do cadastro apontado, e o único e-mail que o sistema usa é o de contato do paciente,
destino das notificações da F4. Guardar qualquer um dos dois também em `user_account` criaria duas
fontes de verdade para o mesmo dado, e a F4 enviaria para a errada no primeiro cadastro
divergente. O raciocínio inteiro está em
[ADR-013](../adr/ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md).

---

## v2 — Agendamento de consultas

![Modelo de dados v2: agendamento](images/v2-agendamento.svg)

Entram `appointment`, `encounter`, `published_event` e `event_delivery`, e com elas o banco do `scheduling-service`
fica completo. É o único agregado de escrita do sistema inteiro: notificação e histórico apenas
reagem aos eventos que estas tabelas geram.

### As regras de negócio da F2 no schema

| Regra | Onde vive | Por quê |
| --- | --- | --- |
| RN1 — `scheduled_at` futura | Serviço | Um `CHECK` com `now()` não é imutável; o PostgreSQL recusa |
| RN2 — médico sem dois horários iguais | **Banco**, índice único parcial | Corrida entre duas requisições simultâneas só o banco resolve |
| RN3 — paciente não agenda | Serviço (`@PreAuthorize`) | É autorização, não dado |

O índice da RN2 é parcial, e é essa a parte que importa:

```sql
CREATE UNIQUE INDEX uk_appointment_schedule_doctor
    ON appointment (doctor_id, scheduled_at)
 WHERE status <> 'CANCELLED';
```

Sem o `WHERE`, remarcar alguém para um horário que já teve uma consulta cancelada passaria a
dar erro de conflito — um bug que só aparece em demonstração, quando alguém cancela e remarca.

### Quem registrou é uma referência, não um texto

`appointment.registered_by_user_id` é chave estrangeira para `user_account`. É o que permite responder
"quais consultas este enfermeiro agendou?" por junção, e é o que faz o verbo que o enunciado dá ao
enfermeiro existir nos dados. Por isso `appointment` **não** tem `created_by`/`last_updated_by`:
seria o mesmo fato com dois nomes e duas chances de divergir.

`cancelled_by_user_id` e `cancelled_at` fazem o mesmo para o cancelamento (F3 FR-014).

### Por que o atendimento é uma tabela

O [ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md) lê "médicos podem editar o histórico"
como *registrar observações clínicas e marcar a consulta como COMPLETED*, e decide que isso é
exclusivo do MÉDICO — é a única diferença concreta entre DOCTOR e NURSE no sistema. Como
coluna anulável no meio de `appointment`, essa decisão era invisível: `notes` ficava ao lado de
`reason`, que qualquer enfermeiro preenche.

Em tabela própria, com `appointment_id` como chave primária, a exclusividade está no schema, o "no
máximo um atendimento por consulta" é a própria PK, e o dia em que o prontuário for pedido já
existe onde colocá-lo.

### A caixa de saída

`published_event` é a tabela que o requisito 4 do enunciado — "enviar uma mensagem ao serviço de
notificações quando uma consulta for criada ou editada" — ganhou no schema. A linha é gravada na
mesma transação que altera a consulta; a publicação lê daqui. Sem ela, um processo que morre entre
o `COMMIT` e o `publish` deixa a consulta gravada, o paciente sem aviso e nenhum erro em lugar
nenhum. O raciocínio completo, e as alternativas recusadas, estão em
[ADR-009](../adr/ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md).

São dois destinos — o tópico Kafka do histórico e a exchange RabbitMQ das notificações
([ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md)) —, por isso o fato e
a entrega ficam em tabelas separadas. `published_event` guarda o fato, uma vez; `event_delivery`
guarda uma linha por `(event_id, channel)`, com `status`, `attempts`, `last_error` e
`delivered_at`. Cada canal tem a sua varredura, e um broker fora do ar não segura o outro. A do
canal `KAFKA` publica em ordem de `occurred_at`, para manter a ordem por consulta na partição.

### Versão

`version` é o `@Version` do controle otimista da F3 (FR-008, FR-009) e, de quebra, o campo que o
histórico usa para descartar evento que chegue fora de ordem (F5 FR-012). É um único número
servindo a duas garantias.

---

## v3 — Notificação ao paciente

![Modelo de dados v3: notificação](images/v3-notificacao.svg)

Entra o segundo banco, com as coleções `notification` e `processed_event`.

> **Este banco não é relacional.** É MongoDB
> ([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)), e o `.dbml` desenha as duas
> coleções como caixas apenas para que elas apareçam na figura dos três serviços — os tipos ali
> são da notação do diagrama. O schema real, com validador JSON Schema e índices, está em
> [`notificacao-mongodb.md`](notificacao-mongodb.md).

### Um documento para os quatro avisos

A F4 manda avisar o paciente em quatro momentos, e não só 24 horas antes: confirmação ao criar
(FR-002), confirmação ao remarcar (FR-002), aviso de cancelamento (FR-005) e o lembrete (FR-003).
`notification` tem um documento para cada, distinguidos por `type`.

A restrição "no máximo um pendente por consulta" vale **só para o lembrete** — duas remarcações
devem mesmo gerar dois avisos de alteração — e continua sendo um índice único **parcial**:

```js
db.notification.createIndex(
  { appointmentId: 1 },
  { unique: true, partialFilterExpression: { type: "REMINDER_24H", status: "PENDING" } }
)
```

### A idempotência virou chave primária

É a razão de peso para este banco ser documento, e não tabela. A F4 FR-008 exige registrar o
anúncio processado junto do efeito; em PostgreSQL isso é uma transação sobre duas tabelas. Aqui o
`_id` é derivado do fato, e a entrega repetida bate chave duplicada:

| Tipo | `_id` | Operação |
| --- | --- | --- |
| `CONFIRMATION`, `CHANGE`, `CANCELLATION` | `{eventId}:{type}` | `insert` |
| `REMINDER_24H` | `reminder:{appointmentId}` | `upsert` — remarcar reescreve o mesmo documento |

Troca-se atomicidade por chave natural: não é preciso que os dois efeitos de um anúncio sejam
atômicos entre si, é preciso que cada um seja idempotente. E é por isso que este serviço **não
precisa de replica set**.

### Por que `notification` repete dados da consulta

`notification` guarda `patientName`, `scheduledAt` e `doctorName` — dados que já existem no
banco do agendamento. Não é desnormalização por descuido: é a única opção. Vinte e quatro horas
depois, na hora de montar o e-mail, o serviço de notificações **não pode** consultar o
agendamento (Princípio IV). Ou o dado viajou junto com o anúncio, ou a mensagem não existe.

Esse é o argumento que decidiu a tecnologia: **este serviço nunca faz uma junção**. Um schema
relacional cujas tabelas nunca se juntam paga o preço do modelo relacional sem usar o que ele dá.

### Os dois espelhos, e as duas proteções

`processed_event` registra o que entrou; `published_event`, no banco do agendamento, registra
o que saiu. É por esses dois que se depura um aviso que não chegou.

E as duas proteções contra repetição se complementam: `processed_event` barra o **anúncio**
(inclusive o de consulta realizada, que não gera efeito nenhum — F4 FR-014), e o `_id` de
`notification` barra o **efeito**. É o que torna seguro expirar `processed_event` por índice TTL
depois de 30 dias: um anúncio antigo reentregue é reprocessado, e aí o `_id` recusa o e-mail
duplicado.

---

## v4 — Modelo final: três bancos

![Modelo de dados v4: modelo final](images/v4-modelo-final.svg)

O Princípio IV da constituição dá a cada serviço o seu banco, em container próprio. São **duas
tecnologias**, não três: o de notificações é MongoDB, os outros dois são PostgreSQL
([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)).

| Banco | Serviço | Tecnologia | Tabelas / coleções | Entra na |
| --- | --- | --- | --- | --- |
| `scheduling` | `scheduling-service` | PostgreSQL | `role`, `user_account`, `user_role`, `patient`, `doctor`, `nurse`, `appointment`, `encounter`, `published_event`, `event_delivery` | Sprint 1 e 2 |
| `notification` | `notification-service` | **MongoDB** | `notification`, `processed_event` | Sprint 3 |
| `history` | `history-service` | PostgreSQL | `patient_history`, `doctor_history`, `appointment_history` | Sprint 4 |

### A fronteira entre bancos não tem chave estrangeira

As linhas **tracejadas** da imagem não são FKs: são identificadores que atravessam a fronteira
dentro do anúncio — pelo Kafka até o histórico, pelo RabbitMQ até as notificações. `notification.appointment_id`, `appointment_history.appointment_id` e
`patient_history.patient_id` são UUIDs soltos, sem `REFERENCES`, porque a tabela de origem
está em outro banco, em outro container. `doctor.id` chega a `doctor_history` do mesmo modo — a
figura omite essa quarta linha para não cruzar as outras.

Consequência aceita, e não efeito colateral esquecido: o histórico pode guardar a consulta de
um paciente que o agendamento removeu. Não há cascade entre serviços — a cópia de leitura é
eventualmente consistente por desenho ([ADR-008](../adr/ADR-008-historico-como-modelo-de-leitura.md)).

### Por que o histórico tem três tabelas, e não uma

A F5 FR-014 exige que campos relacionados pedidos para uma lista sejam resolvidos **em lote**, de
modo que o número de consultas ao banco não cresça com o número de itens. Com uma única tabela
plana, em que o nome do médico era uma cópia dentro de cada linha de consulta, não havia nada que
um DataLoader pudesse agrupar: o requisito ficava sem objeto, e sem teste possível.

`appointment_history` passa a guardar `doctor_id`, e `doctor_history` é a entidade que o
DataLoader agrupa. `patient_history` existe pela mesma razão, e porque o histórico não pode
perguntar o nome do paciente ao agendamento (FR-010).

O filtro por período (TODAS/FUTURAS/PASSADAS) com ordenação e paginação continua saindo de um
índice só, `ix_history_patient_date`, sem junção nenhuma.

A chave primária de `appointment_history` é `appointment_id`, e é ela que faz o `upsert` da F5 FR-011
ser uma linha por consulta, qualquer que seja o número de anúncios recebidos. Por isso este banco
**não** tem `processed_event`: a idempotência aqui é natural (inserir-ou-atualizar pela consulta
e descartar anúncio com `version` menor ou igual), como o
[ADR-010](../adr/ADR-010-consumidores-idempotentes.md) já previa. Quem precisa da tabela de
eventos processados é o serviço de notificações, onde o efeito é um e-mail — e e-mail enviado
não volta.

### Toda coluna do histórico tem fonte no anúncio

É a verificação que o modelo anterior não passava. O contrato do evento está no
[roadmap, seção Contratos](../roadmap.md#contratos); a correspondência é
esta:

| Coluna de `appointment_history` | Campo do anúncio |
| --- | --- |
| `appointment_id`, `version`, `scheduled_at`, `status`, `reason` | `appointmentId`, `version`, `scheduledAt`, `status`, `reason` |
| `patient_id` | `patientId` |
| `doctor_id` | `doctorId` |
| `notes` | `notes` |
| `cancellation_reason` | `cancellationReason` |
| `registered_by_name` | `registeredBy.name` |
| `last_event_id` | `eventId` |
| `updated_at` | instante do processamento |

E para `notification`: `appointment_id`, `data_hora_consulta` e `medico_nome` vêm de `appointmentId`,
`scheduledAt` e `doctorName`; `recipient` de `patientEmail` (nulo quando o paciente não tem
e-mail); `paciente_nome` de `patientName`; `type` do `type` do anúncio; o resto é estado local do
envio.

---

## Convenções do modelo

| Assunto | Convenção | Motivo |
| --- | --- | --- |
| Nome de tabela | Inglês, singular (`user_account`, `appointment`) | ADR-018: todo nome de código em inglês; `user_account` porque `user` é reservada |
| Coluna de auditoria | Inglês (`created_at`, `last_updated_by`) | ADR-018; igual à referência |
| Chave primária | `uuid` com `DEFAULT gen_random_uuid()` | IDs vão para a URL, para o token e para os eventos; sequencial permitiria enumerar recursos |
| Data e hora | `timestamptz` | Consulta tem fuso (`-03:00` no contrato do evento); `timestamp` perderia o deslocamento |
| Domínio fechado | `VARCHAR(n)` + `CHECK`, nunca `CREATE TYPE ... AS ENUM` | Enum nativo do PostgreSQL só evolui por migração de tipo; `@Enumerated(STRING)` do JPA grava texto |
| Texto livre longo | `text` (observações) ou `varchar(500)` (motivo) | A F2 FR-007 limita o motivo a 500; observações clínicas não têm limite declarado |
| Autoria de domínio | Chave estrangeira para `user_account` | Login copiado não faz junção e não sobrevive à renomeação (ADR-013) |
| Exclusão | `CASCADE` em `user_role`, `encounter`, `published_event` e `event_delivery` | O que não existe sem o pai morre com ele; apagar paciente, médico ou perfil em uso é `RESTRICT` |
| Nome de campo no MongoDB | `camelCase` em inglês (`scheduledAt`) | Convenção do Mongo e do Spring Data; o `snake_case` é convenção do SQL, não do documento |
| Chave de documento | `_id` **derivado do fato**, nunca aleatório | É o que substitui a transação: entrega repetida bate chave duplicada (ADR-015) |

### O que o DBML não consegue dizer

Quatro garantias do modelo não cabem na notação e por isso estão escritas nas `Note` das tabelas,
para não se perderem na hora de escrever a migração:

1. `uk_appointment_schedule_doctor` — índice único **parcial** (RN2 da F2).
2. `uk_notification_pending_reminder` — índice único **parcial** (F4 FR-003).
3. `ck_user_account_one_person` — o `CHECK` com `num_nonnulls` (F1 FR-013).
4. Os `CHECK` dos domínios fechados, que o diagrama desenha como `Enum`.

E há um quinto, de natureza diferente: **o DBML não descreve um banco de documentos**. Os
tipos das duas coleções de notificação, no diagrama, são aproximações; o `$jsonSchema`, os
índices e as convenções de `_id` estão em [`notificacao-mongodb.md`](notificacao-mongodb.md).

Também não cabe, e vive na aplicação: a coerência entre perfil e vínculo (`ROLE_PATIENT`
precisa de `patient_id`, `ROLE_DOCTOR` de `doctor_id`, `ROLE_NURSE` de `nurse_id`).
Um `CHECK` não enxerga outra tabela, e a F1 trata a incoerência como erro de dados
inconsistentes na emissão do token (`User.checkPersonMatchesRole()`) — verificação de
serviço, não de schema. Um trigger faria o banco cuidar disso, ao custo de uma regra de negócio
escondida fora do código; foi recusado.

---

## Do diagrama para a migração

O desenho vira migração nas sprints correspondentes. Cada banco usa a ferramenta da sua
tecnologia — **Flyway** no PostgreSQL, **Mongock** no MongoDB —, e a regra é a mesma nas duas:
migração já aplicada nunca é editada; o schema evolui por uma versão nova.

| Banco | Ferramenta | Migração | Conteúdo | Sprint |
| --- | --- | --- | --- | --- |
| `scheduling` | Flyway | `V1__identity_and_people.sql` | v1 + carga inicial dos três perfis, dos cadastros e dos usuários de demonstração (BCrypt) | 1 |
| `scheduling` | Flyway | `V2__appointment_and_encounter.sql` | `appointment` + índice parcial da RN2 + `encounter` | 2 |
| `scheduling` | Flyway | `V3__published_event.sql` | A caixa de saída: `published_event` e `event_delivery` | 2 |
| `notification` | **Mongock** | `V001__colecoes_e_validadores` | As duas coleções com `$jsonSchema` | 3 |
| `notification` | **Mongock** | `V002__indices` | Varredura, único parcial, TTL | 3 |
| `history` | Flyway | `V1__appointment_history.sql` | v4, parte de histórico | 4 |

Cada serviço começa em `V1`, com o seu próprio histórico de migrações. O `notification-service`
não usa Flyway: o banco dele é só MongoDB. O histórico sobe na Sprint 1
sem tabelas — só verifica o token (F1 FR-011) — e ganha a sua migração na Sprint 4.

## Como mexer no modelo

1. Editar o `.dbml` da versão. Para conferir o desenho, colar o arquivo em
   [dbdiagram.io](https://dbdiagram.io/d) → *Import* → *From DBML*.
2. Regerar as imagens:

   ```powershell
   python docs/db/tools/dbml_to_svg.py
   ```

   O script ([`tools/dbml_to_svg.py`](tools/dbml_to_svg.py)) lê os próprios `.dbml` e
   desenha o SVG, sem dependência externa. A posição das caixas fica em `LAYOUTS`, no fim do
   arquivo; o resto — tabelas, colunas, chaves, índices, relacionamentos — vem do DBML. A
   imagem é derivada do diagrama justamente para as duas não divergirem. Tabela sem posição no
   layout vira aviso na saída do script, e não some em silêncio.
3. Se a mudança alterar comportamento, a `spec.md` correspondente muda **antes** (Princípio I).

## Referências

- Fase 2, Modelagem de Banco de Dados: [Aula 2 — Modelagem relacional](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf)
  (p. 5: normalização; p. 6: desnormalização e chave estrangeira; p. 23: integridade referencial);
  [Aula 3 — Índices](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-03-indice-procedures-functions-e-views.pdf);
  [Aula 4 — Modelagem para NoSQL](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-04-modelagem-para-nosql.pdf) (p. 4–7).
- Fase 2, Spring Data: [Aula 1 — JPA](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-01-introducao-ao-spring-data-jpa.pdf) (p. 5–11);
  [Aula 4 — MongoDB](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf) (p. 8–15: índices e repositórios);
  [Aula 6 — Teorema CAP](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf) (p. 7–9: consistência eventual).
- Fase 3, Arquitetura Distribuída: [Aula 1](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf) (p. 17: banco por microsserviço).
- Projeto de referência da Fase 2: [`docs/modelo-dados`](../referencias/projetos/postech-fase2-restaurantes-app/docs/modelo-dados/) (formato DBML e imagem por versão).

## Pontos fixados na revisão final

Quatro pontos que nenhum FR exigia foram decididos na revisão final da Sprint 0, para que os
`plan.md` partam de um modelo fechado:

| Ponto | Decisão | Por quê |
| --- | --- | --- |
| `patient.cpf` obrigatório e único | **Mantido** obrigatório e único | É a identificação do paciente num hospital; a carga de demonstração traz CPF válido para todos |
| `notification.paciente_nome` | **Mantido** | Sem ele o e-mail não tem como saudar o paciente, e o serviço não pode consultar o agendamento (Princípio IV) |
| `appointment_history.last_event_id` | **Mantido** | Rastreabilidade: diz qual anúncio produziu a linha, e é o que se procura no Kafka UI ao investigar uma divergência |
| `doctor_history.specialty` | **Mantido** | O anúncio já a carrega (F2 FR-009) e o tipo `MedicoDTO` a expõe; custo zero de manter, e evita migração quando uma tela pedir |
