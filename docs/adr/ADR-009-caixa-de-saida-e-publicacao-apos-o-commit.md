# ADR-009 — Caixa de saída transacional e publicação após o commit

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O anúncio é gravado na mesma transação da consulta (caixa de saída) e publicado depois do commit, uma entrega por canal, com varredura a cada 5 s.

## Contexto

O requisito 4 do enunciado manda o agendamento "enviar uma mensagem ao serviço de notificações
quando uma consulta for criada ou editada". Gravar no PostgreSQL e publicar nos brokers (Kafka e
RabbitMQ, ADR-006) são recursos sem transação comum, e a ordem decide qual falha é possível:

- publicar **antes** do commit → anúncio de consulta que o rollback desfez (mentira);
- publicar **depois** do commit, direto → se o processo cair entre o commit e o envio, a consulta
  existe e o anúncio nunca sai, sem erro em lugar nenhum (perda silenciosa).

As specs F2 e F3 exigem as duas coisas: nada anunciado se nada foi gravado, e exatamente um
anúncio por fato gravado.

## Decisão

**Caixa de saída (transactional outbox)** no banco do agendamento, com **uma entrega por canal**:

| Tabela | Uma linha por | Colunas |
| --- | --- | --- |
| `evento_publicado` | anúncio | `id` (= `eventId`), `tipo`, `consulta_id`, `versao`, `payload` jsonb, `ocorrido_em` |
| `evento_entrega` | anúncio × canal | `evento_id`, `canal` (KAFKA, RABBITMQ), `status` (PENDENTE, PUBLICADO), `tentativas`, `ultimo_erro`, `entregue_em` |

Na Arquitetura Limpa (ADR-002):

1. O caso de uso, dentro de `IUnitOfWork.execute(...)`, grava a consulta e registra o anúncio
   pela porta `IAnuncioGateway` — o anúncio e uma entrega pendente por canal, **mesma transação**.
   O caso de uso não sabe que existe broker.
2. Quando a unidade de trabalho retorna (commit confirmado), o `ConsultaController` (adapter)
   aciona `IAnuncioPublisher.publicarPendentes()` — o **caminho rápido**, no mesmo molde do
   "e-mail sai depois do commit" da referência da Fase 2.
3. Uma **varredura periódica por canal** (`@Scheduled`, em `infrastructure/messaging/kafka` e
   `infrastructure/messaging/rabbitmq`) publica o que ficou `PENDENTE` porque o caminho rápido
   falhou. No canal KAFKA, em ordem de `ocorrido_em`, para não inverter a ordem de uma consulta.
4. Publicar marca a entrega daquele canal `PUBLICADO`; um broker fora do ar não segura o outro. Publicar duas vezes é inofensivo: o `id` da linha é o
   `eventId`, e todo consumidor é idempotente (ADR-010).

## Alternativas consideradas

**Só `@TransactionalEventListener(AFTER_COMMIT)`.** Parece suficiente à primeira vista. Recusada como único
mecanismo: deixa a perda silenciosa — exatamente a falha que o enunciado pede para não ter.

**Publicar dentro da transação.** Recusada: anuncia o que o rollback desfaz.

**Publisher confirms com retry em memória.** Reduz a janela, não a fecha: o retry morre com o
processo.

**CDC (Debezium no WAL).** Maior garantia e maior custo: mais um serviço de infraestrutura para
um sistema didático de três microsserviços.

## Consequências

- Existe resposta para "este fato virou mensagem, e em qual canal?": uma linha em
  `evento_publicado` e uma por canal em `evento_entrega`, com `status` e `entregue_em` — espelho de
  `evento_processado` no notificações.
- A entrega continua "pelo menos uma vez" e pode repetir mais (caminho rápido + varredura);
  tolerável porque os consumidores são idempotentes.
- Testes obrigatórios: rollback não deixa linha nem publica; publicação impedida deixa a linha
  `PENDENTE` só naquele canal, e a varredura a publica depois.
- Expurgo de linhas publicadas antigas fica como melhoria, não como requisito.

## Referências

- Fase 2: [Spring Data, Aula 3](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-03-integracao-com-sql-mysql.pdf) (p. 10: gerenciamento de transações)
- Fase 3: [Mensageria, Aula 1](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf) (p. 6: mensagens não se perdem diante de falhas)
- Projeto de referência: [`postech-fase2-restaurantes-app`](../referencias/projetos/postech-fase2-restaurantes-app/docs/arquitetura/04-frameworks-drivers.md) (efeito externo depois do commit).
- Richardson, *Microservices Patterns*, cap. 3 (*transactional outbox*).
