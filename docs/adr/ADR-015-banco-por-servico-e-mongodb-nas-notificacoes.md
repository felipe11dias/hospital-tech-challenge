# ADR-015 — Um banco independente por serviço, e MongoDB nas notificações

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** Um banco por serviço, sem credencial compartilhada: PostgreSQL no agendamento e no histórico, MongoDB nas notificações.

## Contexto

A concepção fixa que agendamento e histórico têm **bancos independentes**, e a separação
do enunciado (ADR-001) vale também para os dados: cada microsserviço "gerencia seu próprio banco
de dados, evitando dependências entre serviços" (Fase 3, Arquitetura Distribuída, Aula 1, p. 17).
Falta decidir a tecnologia de cada um.

## Decisão

| Serviço | Banco | Container | Migração | Por quê |
| --- | --- | --- | --- | --- |
| agendamento | PostgreSQL 16, base `agendamento` | `hospital-db-agendamento` (:5433) | Flyway | regras relacionais: FK, `CHECK`, índice único parcial da agenda do médico, `@Version`, caixa de saída na mesma transação |
| histórico | PostgreSQL 16, base `historico` | `hospital-db-historico` (:5435) | Flyway | junção paciente/médico ↔ consulta, paginação ordenada por índice, resolução em lote do médico |
| notificações | MongoDB 8, base `notificacao` | `hospital-db-notificacao` (:27017) | Mongock | nunca faz junção; o formato varia com o tipo; a idempotência cabe no `_id` |

Regras:

- **Nenhuma chave estrangeira atravessa bancos.** O que cruza a fronteira é o UUID dentro do
  anúncio; no destino ele é um "vínculo lógico", sem FK.
- **Nenhum serviço tem a credencial do banco de outro** — nem no `docker-compose.yml`, nem nos
  testes.
- **Schema só por migração versionada**; JPA com `ddl-auto: validate`.

Três mecanismos do MongoDB sustentam a escolha nas notificações: `_id` derivado do anúncio
(idempotência sem transação), índice TTL em `evento_processado` (expurgo automático em 30 dias)
e `findOneAndUpdate` atômico por documento para reivindicar o lembrete vencido (equivalente ao
`SELECT … FOR UPDATE SKIP LOCKED`), além do índice único parcial do lembrete pendente.

## Alternativas consideradas

**Um PostgreSQL compartilhado com um schema por serviço.** Recusada: um único container, uma
credencial com acesso a tudo, e a fronteira passaria a depender de disciplina.

**PostgreSQL também nas notificações.** Viável; recusada porque exigiria
transação entre duas tabelas para cada anúncio e expurgo manual de `evento_processado`.

**MongoDB também no histórico.** Recusada: a F5 pede junção com o médico em lote e paginação
ordenada, que o relacional resolve com índice e sem pipeline de agregação.

**Cassandra ou OpenSearch no histórico.** Recusadas: o volume é pequeno, as consultas são por
paciente e período com paginação, e o upsert condicional por versão (ADR-008) é uma instrução só
no PostgreSQL. Um banco orientado a escrita em massa ou a busca textual traria operação a mais sem
nenhuma consulta que o exija.

## Consequências

- Três containers de banco no `docker-compose.yml`, cada um só com a sua base.
- O projeto é poliglota na persistência, e cada escolha está justificada pelo invariante que o
  serviço precisa garantir.
- O modelo de dados é documentado por serviço em [`docs/db/`](../db/README.md); as coleções do
  MongoDB em [`docs/db/notificacao-mongodb.md`](../db/notificacao-mongodb.md).

## Referências

- Fase 3: [Arquitetura Distribuída, Aula 1](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf) (p. 17)
- Fase 2: [Modelagem, Aula 4 — NoSQL](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-04-modelagem-para-nosql.pdf) (p. 4–7: documentos e agregação); [Spring Data, Aula 4 — MongoDB](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf) (p. 8–15: repositórios e índices); [Spring Data, Aula 6 — CAP](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf) (p. 7–9).
