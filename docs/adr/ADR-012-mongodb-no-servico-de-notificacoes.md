# ADR-012 — MongoDB no serviço de notificações

- **Status**: Aceita
- **Data**: 2026-11-29
- **Decisores**: Felipe Dias Mac Dowell

## Contexto

Até aqui os três serviços usavam PostgreSQL, por decisão da tabela **Stack Obrigatória** da
constituição. Revendo cada serviço pelo invariante que ele precisa garantir — e não pelo formato
dos dados —, o de notificações destoa dos outros dois.

O agendamento tem um invariante que atravessa linhas e exige o banco para resolver corrida ("um
médico não tem duas consultas não canceladas no mesmo instante"), além de escrita atômica em
várias tabelas e integridade referencial entre nove delas. É relacional sem discussão.

O serviço de notificações não tem nada disso. Ele **nunca faz uma junção** — não poucas, nenhuma:
o Princípio IV o proíbe de consultar o agendamento, então `paciente_nome`, `data_hora_consulta` e
`medico_nome` já chegam copiados dentro do anúncio. Um schema relacional cujas tabelas nunca se
juntam está pagando o preço do modelo relacional sem usar o que ele dá.

Além disso, o formato varia legitimamente com o tipo da notificação:

| tipo / desfecho | `motivo_falha` | `enviada_em` | `enviar_em` futuro |
| --- | --- | --- | --- |
| `CONFIRMACAO` | — | sim | não (é agora) |
| `LEMBRETE_24H` | — | sim | sim |
| `SEM_DESTINATARIO` | **sim** | — | — |
| `FALHA` | **sim** | — | sim |

Em tabela, são colunas esparsas: quatro a seis nulas em qualquer linha, com a obrigatoriedade
dependendo do `tipo`.

## Decisão

O `notificacao-service` passa a usar **MongoDB**, com duas coleções: `notificacao` e
`evento_processado`. O `agendamento-service` e o `historico-service` seguem em **PostgreSQL**,
cada um com o seu banco — a fronteira do Princípio IV não muda, só a tecnologia de um dos lados.

Três mecanismos do MongoDB sustentam a decisão, e são eles que a tornam mais do que preferência.

**1. A idempotência vira chave primária, e a transação desaparece.** A F4 FR-008 exige registrar
de forma durável o anúncio já processado, no mesmo instante lógico do efeito. Em PostgreSQL isso
é uma transação sobre duas tabelas. Aqui, o `_id` de cada notificação é derivado do evento que a
originou:

```js
db.notificacao.insertOne({ _id: `${eventId}:LEMBRETE_24H`, consultaId, enviarEm, ... })
// entrega repetida → E11000 duplicate key → descarta e segue
```

Um anúncio de consulta agendada produz dois efeitos (confirmação e lembrete); num `bulkWrite` não
ordenado, a reentrega reinsere os dois, o que já existia bate chave duplicada e é ignorado, e o
que faltava entra. **Não é preciso que os dois sejam atômicos entre si — é preciso que cada um
seja idempotente**, que é a garantia mais forte das duas e a que sobrevive a reinício de processo.

**2. O índice TTL resolve o crescimento sem limite.** `evento_processado` cresce para sempre, e
isso estava registrado como limitação conhecida, com expurgo adiado para "melhoria". Deixa de ser
problema:

```js
db.evento_processado.createIndex({ processadoEm: 1 }, { expireAfterSeconds: 2592000 })
```

**3. As duas garantias que pareciam depender do PostgreSQL não dependem.**

```js
// F4 FR-003 — no máximo um lembrete pendente por consulta
db.notificacao.createIndex(
  { consultaId: 1 },
  { unique: true, partialFilterExpression: { tipo: "LEMBRETE_24H", status: "PENDENTE" } }
)

// F4 FR-006 + FR-007 — reivindicar o vencido sem dois processos enviarem o mesmo e-mail
db.notificacao.findOneAndUpdate(
  { status: "PENDENTE", enviarEm: { $lte: agora } },
  { $set: { status: "ENVIANDO" }, $inc: { tentativas: 1 } },
  { sort: { enviarEm: 1 } }
)
```

O índice único parcial existe em MongoDB (`partialFilterExpression`), e o `findOneAndUpdate` é
atômico por documento — equivalente ao `SELECT … FOR UPDATE SKIP LOCKED` do PostgreSQL.

## Alternativas consideradas

**Manter PostgreSQL nos três serviços.** É a opção de menor risco: uma tecnologia, um driver, uma
ferramenta de migração, um módulo Testcontainers. E `SELECT … FOR UPDATE SKIP LOCKED` é a
ferramenta mais limpa que existe para fila de trabalho. Recusada porque o serviço não usa nada do
que o relacional cobra — e porque o TTL e o `_id` derivado do evento eliminam, cada um, uma
complexidade que no PostgreSQL seria código nosso.

**Cassandra ou Elasticsearch no histórico, fechando três tecnologias.** Avaliados e recusados
nesta mesma rodada. Para o histórico, Cassandra encaixa bem na leitura (toda query da F5 carrega
`pacienteId`, que é chave de partição perfeita) e `USING TIMESTAMP :versao` resolveria a F5 FR-012
de graça — mas `data_hora` seria *clustering column*, e remarcar uma consulta muda a `data_hora`:
o upsert criaria uma linha nova e deixaria a antiga, obrigando a um par de tabelas com `DELETE` +
`INSERT` em batch logado. Elasticsearch não tem esse problema, mas a F5 declara que não há busca
textual nem filtro arbitrário — seria o contêiner mais pesado para não usar o que ele faz de
melhor. Decidiu-se por **duas tecnologias, não três**: o ganho didático da terceira não pagava o
custo operacional.

**Redis no serviço de notificações.** O conjunto ordenado por instante de envio é o padrão
clássico para trabalho agendado. Recusado: a notificação é registro durável com máquina de
estados e contagem de tentativas, não um item efêmero de fila.

## Consequências

- O projeto passa a ser poliglota na persistência, e a constituição foi emendada (1.1.0): o
  Princípio IV deixa de dizer "PostgreSQL" e passa a exigir banco próprio com migração versionada,
  seja qual for a tecnologia.
- **Flyway deixa de valer no notificacao-service.** A migração `V1__baseline.sql` dele perde o
  sentido e dá lugar a Mongock, com os índices (único parcial, TTL e o de varredura) criados por
  changelog versionado — e não "na subida da aplicação", que não é migração, é efeito colateral.
- Passa a ser obrigatório um **validador JSON Schema** na coleção `notificacao`. O PostgreSQL dava
  de graça o que o MongoDB não dá: `NOT NULL`, o domínio fechado de `status` e `tipo`, e os tipos
  das colunas. Sem o validador, isso vira confiança no código, e a primeira escrita errada só
  aparece no envio.
- `docker compose up` passa a subir um MongoDB. Se o serviço vier a usar transação de múltiplos
  documentos, o contêiner precisa ser um **replica set de nó único** (`--replSet rs0` +
  `rs.initiate()`) — o desenho do `_id` derivado do evento existe justamente para que isso não
  seja necessário.
- Os testes do serviço passam a usar o módulo MongoDB do Testcontainers, e o `docs/db/*.dbml`
  deixa de ser a notação certa para este banco: o schema das coleções passa a viver em
  [`docs/db/notificacao-mongodb.md`](../db/notificacao-mongodb.md), em JSON Schema e índices.
- O histórico **continua em PostgreSQL**, e com isso a F5 FR-002 (paginação com total e número de
  página) e a FR-014 (resolução em lote) seguem exatamente como estão na spec — era o que as duas
  alternativas recusadas obrigariam a mudar.
