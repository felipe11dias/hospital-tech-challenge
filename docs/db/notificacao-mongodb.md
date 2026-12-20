# Banco de notificações — MongoDB

Schema do banco do `notification-service`, que é o único dos três que **não** é relacional
([ADR-015](../adr/ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md)). O `.dbml` do modelo desenha
estas duas coleções como caixas, para que elas apareçam na figura dos três serviços, mas a
notação de lá é relacional e não descreve o que está aqui. **Este arquivo é a fonte.**

> Como as demais pastas de `docs/db/`, isto é desenho. Nenhum changelog Mongock é escrito aqui:
> pelo Princípio I, o código da F4 só nasce depois de `specs/004-notificacao/plan.md` e
> `tasks.md`.

| Coleção | Papel | Requisitos |
| --- | --- | --- |
| `notification` | A intenção de avisar o paciente, nos quatro tipos | F4 FR-002 a FR-007, FR-012, FR-013 |
| `processed_event` | Anúncio já aplicado, para entrega repetida não repetir efeito | F4 FR-008, FR-014 |

---

## Por que documento, e não tabela

Três fatos deste serviço, em ordem de peso:

1. **Ele nunca faz uma junção.** Não poucas — nenhuma. O Princípio IV o proíbe de consultar o
   agendamento, então nome do paciente, data da consulta e nome do médico chegam copiados dentro
   do anúncio. Um schema relacional cujas tabelas nunca se juntam paga o preço do modelo
   relacional sem usar o que ele dá.
2. **O formato varia com o tipo**, e varia legitimamente: `NO_RECIPIENT` usa `failureReason` e
   não usa `sentAt`; `CONFIRMATION` é o contrário. Em tabela são colunas esparsas.
3. **A idempotência cabe na chave primária**, o que dispensa transação — ver abaixo.

---

## `_id`: duas convenções, e a razão de cada uma

É a decisão central deste banco. O `_id` não é aleatório: ele é **derivado do fato**, e é isso
que torna a entrega repetida inofensiva sem transação nenhuma.

| Tipo | `_id` | Operação | Por quê |
| --- | --- | --- | --- |
| `CONFIRMATION`, `CHANGE`, `CANCELLATION` | `{eventId}:{type}` | `insert` | São avisos pontuais: cada anúncio gera o seu. Reentrega bate `E11000 duplicate key` e é descartada |
| `REMINDER_24H` | `reminder:{appointmentId}` | `upsert` (`$set` em `sendAt`) | A F4 FR-003 exige **exatamente um** lembrete pendente por consulta. Com `_id` por consulta, remarcar é reescrever o mesmo documento — não cancelar um e criar outro, que esbarraria no índice único |

O ganho geral: **troca-se "atomicidade" por "chave natural"**. Um anúncio de consulta agendada
produz dois efeitos (a confirmação e o lembrete). Num `bulkWrite` não ordenado, a reentrega
tenta os dois: o que já existe é recusado pela chave, o que faltava entra. Não é preciso que os
dois sejam atômicos entre si — é preciso que cada um seja idempotente, que é a garantia mais
forte das duas e a que sobrevive a um processo que morre no meio.

É por isso que este serviço **não precisa de replica set**. Transação de múltiplos documentos no
MongoDB exige um; o desenho acima existe para que ela não seja necessária.

---

## Coleção `notification`

```js
{
  _id:           "a3f1…:CONFIRMATION",   // ver convenções acima
  appointmentId: UUID("9f1c…"),          // vínculo lógico com scheduling.appointment.id
  type:          "CONFIRMATION",         // CONFIRMATION | CHANGE | CANCELLATION | REMINDER_24H
  channel:       "EMAIL",
  recipient:     "maria@exemplo.com",    // ausente quando o paciente não tem e-mail
  patientName:   "Maria Souza",
  scheduledAt:   ISODate("2026-11-25T17:30:00Z"),
  doctorName:    "Dr. Gregory House",
  sendAt:        ISODate("2026-11-24T17:30:00Z"),
  status:        "PENDING",              // PENDING | SENDING | SENT | CANCELLED | NO_RECIPIENT | FAILED
  sentAt:        null,
  attempts:      0,
  failureReason: null,
  createdAt:     ISODate("…"),
  updatedAt:     ISODate("…")
}
```

`patientName`, `scheduledAt` e `doctorName` são cópias vindas do anúncio
(*event-carried state transfer*). Não é desnormalização por descuido: 24 horas depois, na hora de
montar o e-mail, este serviço não pode consultar o agendamento.

### Estados

```
                      ┌──────────────────┐
   anúncio ──────────►│     PENDING      │
                      └──┬────────┬──────┘
   sem e-mail ───────────┘        │  varredura reivindica
   (NO_RECIPIENT)                 ▼
                           ┌─────────────┐   envio ok    ┌──────────┐
                           │   SENDING   ├──────────────►│   SENT   │
                           └──────┬──────┘               └──────────┘
                                  │ falha
                    ┌─────────────┴──────────────┐
                    ▼                            ▼
            volta a PENDING               FAILED (3 tentativas)
            (F4 FR-012)                   (F4 FR-009)

   consulta cancelada ────────────────► CANCELLED (só a partir de PENDING)
```

`NO_RECIPIENT` é a F4 FR-013 e **não é falha de infraestrutura**: o motivo fica em
`failureReason`, o anúncio é marcado como processado, e nada é tentado de novo.

### Índices

```js
// F4 FR-006 — varredura do minuto: os pendentes vencidos
db.notification.createIndex({ status: 1, sendAt: 1 }, { name: "ix_notification_sweep" })

// F4 FR-003 — no máximo um lembrete PENDING por consulta (índice único PARCIAL)
db.notification.createIndex(
  { appointmentId: 1 },
  {
    name:                    "uk_notification_pending_reminder",
    unique:                  true,
    partialFilterExpression: { type: "REMINDER_24H", status: "PENDING" }
  }
)

// consultas por consulta (cancelamento, diagnóstico)
db.notification.createIndex({ appointmentId: 1, type: 1 }, { name: "ix_notification_appointment_type" })
```

O índice único é **parcial** de propósito, e vale só para o lembrete: duas remarcações devem
mesmo gerar duas notificações de `CHANGE`. Sem o `partialFilterExpression`, a segunda
remarcação daria erro de chave duplicada.

### Reivindicar o vencido sem dois processos enviarem o mesmo e-mail

```js
db.notification.findOneAndUpdate(
  { status: "PENDING", sendAt: { $lte: agora } },
  { $set: { status: "SENDING", updatedAt: agora }, $inc: { attempts: 1 } },
  { sort: { sendAt: 1 } }
)
```

Operação atômica sobre um documento — é o equivalente ao `SELECT … FOR UPDATE SKIP LOCKED` do
PostgreSQL, e é o que cumpre a F4 FR-007 ("cada notificação enviada no máximo uma vez") quando há
mais de uma instância do serviço.

### Validador

O MongoDB não tem `NOT NULL`, `CHECK` nem tipo de coluna. O que o PostgreSQL dava de graça passa
a ser um validador explícito — sem ele, a primeira escrita errada só aparece na hora do envio:

```js
db.createCollection("notification", {
  validator: { $jsonSchema: {
    bsonType: "object",
    required: ["_id", "appointmentId", "type", "channel", "patientName",
               "scheduledAt", "doctorName", "sendAt", "status",
               "attempts", "createdAt", "updatedAt"],
    properties: {
      _id:           { bsonType: "string" },
      appointmentId: { bsonType: "binData" },
      type:          { enum: ["CONFIRMATION", "CHANGE", "CANCELLATION", "REMINDER_24H"] },
      channel:       { enum: ["EMAIL"] },
      recipient:     { bsonType: ["string", "null"] },
      status:        { enum: ["PENDING", "SENDING", "SENT", "CANCELLED",
                                 "NO_RECIPIENT", "FAILED"] },
      attempts:       { bsonType: "int", minimum: 0 },
      failureReason:      { bsonType: ["string", "null"], maxLength: 500 }
    }
  }},
  validationLevel: "strict",
  validationAction: "error"
})
```

---

## Coleção `processed_event`

```js
{
  _id:           UUID("5b0d…"),   // é o eventId do anúncio
  type:          "APPOINTMENT_COMPLETED",
  appointmentId: UUID("9f1c…"),
  occurredAt:    ISODate("…"),    // instante do fato, declarado pelo produtor
  processedAt:   ISODate("…")     // instante em que este serviço o aplicou
}
```

**Por que ela existe, se o `_id` de `notification` já barra a repetição?** Porque nem todo anúncio
produz notificação. A F4 FR-014 manda marcar como processado o anúncio de *consulta realizada*,
que não gera e-mail nem lembrete. Sem este documento, um anúncio sem efeito seria reprocessado
para sempre.

As duas proteções se complementam: este documento barra o **anúncio**; o `_id` de `notification`
barra o **efeito**.

### Índices

```js
db.processed_event.createIndex({ appointmentId: 1 }, { name: "ix_processed_event_appointment" })

// expurgo automático: 30 dias
db.processed_event.createIndex(
  { processedAt: 1 },
  { name: "ttl_processed_event", expireAfterSeconds: 2592000 }
)
```

O TTL resolve um problema que ficou registrado como limitação enquanto este banco era relacional
("a tabela cresce indefinidamente; expurgo fica como melhoria"). Aqui o servidor varre sozinho.

**E o TTL é seguro** justamente por causa da dupla proteção: se um anúncio muito antigo for
reentregue depois do expurgo, ele é reprocessado — e aí o `_id` de `notification` recusa o efeito
duplicado. Perde-se uma varredura de CPU, não se manda um e-mail a mais.

---

## De onde vem cada campo

Toda coleção alimentada por evento precisa ter origem para cada campo — é a verificação que o
modelo tem de passar. O contrato do anúncio está no
[roadmap, seção Contratos](../roadmap.md#contratos).

| Campo | Origem |
| --- | --- |
| `appointmentId`, `scheduledAt` | `appointmentId`, `scheduledAt` |
| `patientName`, `recipient` | `patientName`, `patientEmail` (ausente ⇒ `NO_RECIPIENT`) |
| `doctorName` | `doctorName` |
| `type` | derivado do `type` do anúncio |
| `sendAt` | `scheduledAt − 24h` no lembrete; instante atual nos demais (F4 FR-004) |
| `_id` | `eventId` + tipo, ou `appointmentId` no lembrete |
| `status`, `attempts`, `sentAt`, `failureReason`, `channel` | estado local do envio |
| `processed_event.*` | `eventId`, `type`, `appointmentId`, `occurredAt` + instante local |

---

## Migrações

Flyway não vale aqui. O equivalente é **Mongock**, com changelog versionado no repositório —
criar índice na subida da aplicação não é migração, é efeito colateral, e não dá rastro do que
foi aplicado em qual ambiente.

| Changelog | Conteúdo | Sprint |
| --- | --- | --- |
| `V001__colecoes_e_validadores` | `createCollection` das duas coleções com `$jsonSchema` | 3 |
| `V002__indices` | Varredura, único parcial, consulta+tipo, consulta e TTL | 3 |

Changelog já aplicado nunca é editado: o schema evolui por `V003`, `V004`, e assim por diante —
a mesma regra do Flyway nos outros dois bancos.
