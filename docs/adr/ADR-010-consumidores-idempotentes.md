# ADR-010 — Consumidores idempotentes

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** Todo anúncio carrega um `eventId` gerado na origem; as notificações deduplicam pelo `_id` derivado e o histórico pela versão da consulta.

## Contexto

Os dois brokers (ADR-006) garantem entrega **pelo menos uma vez**. No RabbitMQ, a mensagem é
reentregue quando o consumidor cai antes do ack, quando a conexão cai no meio do processamento ou
quando o retry do listener reprocessa. No Kafka, o consumidor relê a partir do último offset
confirmado: se cair entre o commit no banco e a confirmação do offset, recebe o anúncio de novo; e a
reconstrução do histórico relê tudo de propósito. A caixa de saída (ADR-009) acrescenta outra fonte de repetição. Sem tratamento, o
paciente recebe dois e-mails (F4) ou o histórico duplica uma consulta (F5).

## Decisão

Todo anúncio carrega um `eventId` (UUID) **gerado na origem do fato** — é a chave da linha da
caixa de saída —, e não no envio, para que um reenvio mantenha o mesmo identificador. Cada
consumidor é idempotente do jeito que o seu banco favorece:

- **Notificações (MongoDB, ADR-015)**: o `_id` de cada notificação é derivado do anúncio
  (`eventId:tipo`; `lembrete:consultaId` para o lembrete), então a reentrega bate chave duplicada
  e é descartada; a coleção `evento_processado` registra também os anúncios que não geram
  notificação (consulta realizada), com TTL de 30 dias.
- **Histórico (PostgreSQL)**: idempotência natural — upsert por `consulta_id` e descarte de
  anúncio com `versao` menor ou igual à registrada (ADR-008). Sem tabela de deduplicação.

## Alternativas consideradas

**Confiar no ack.** Recusada: contraria a semântica do broker e reprova a F4.

**Deduplicação em memória.** Recusada: perde o estado ao reiniciar — e a demonstração da F4 é
justamente parar e religar o notificações.

**Plugin de deduplicação do RabbitMQ.** Recusada: empurra a garantia para a infraestrutura e não
protege contra o retry do próprio listener.

## Consequências

- Nenhum e-mail em dobro por reentrega, e nenhuma consulta duplicada no histórico.
- O efeito e o registro de processado precisam ser idempotentes **cada um** — não atômicos entre
  si —, o que o `_id` derivado garante sem transação.
- Gerar o `eventId` no publicador quebraria a idempotência: proibido.

## Referências

- Fase 3, Mensageria: [Aula 5](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) (p. 8: ack e reentrega); [Aula 3](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (p. 6: retomada pelo offset).
- Hohpe e Woolf, *Enterprise Integration Patterns* (*Idempotent Receiver*).
