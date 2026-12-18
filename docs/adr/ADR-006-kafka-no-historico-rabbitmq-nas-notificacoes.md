# ADR-006 — Kafka para o histórico, RabbitMQ para as notificações

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O histórico recebe os anúncios pelo Kafka (ordem por consulta, tópico compactado, reconstrução); as notificações, pelo RabbitMQ (ack, retry e DLQ por mensagem).

## Contexto

O enunciado exige comunicação assíncrona entre os serviços e oferece RabbitMQ **ou** Kafka. Os dois
foram estudados na Fase 3 ([Mensageria, Aulas 1 a 5](#referências)), então a escolha precisa sair da
natureza do problema, não da preferência pela ferramenta.

O fato é sempre o mesmo — "algo aconteceu com uma consulta" —, mas os dois consumidores o tratam de
formas opostas:

- **O histórico é uma projeção.** Mantém uma cópia de leitura de cada consulta (ADR-008). Precisa
  aplicar os anúncios de uma consulta **na ordem** em que aconteceram e precisa poder ser **refeito**
  relendo o passado, se o banco for perdido ou o schema mudar — sem pedir nada ao agendamento, o que
  o ADR-001 proíbe. Numa fila, a ordem se perde quando a mensagem volta ou há mais de um consumidor,
  e uma mensagem consumida não pode ser relida.
- **As notificações são tarefas.** Cada anúncio vira um aviso ao paciente. A falha típica é o SMTP
  fora do ar por minutos, e a F4 exige confirmação por mensagem, novas tentativas com espera e uma
  fila de mensagens mortas, sem que uma mensagem com problema segure as outras.

O Kafka guarda um log particionado: dentro da partição a ordem é garantida, e o consumidor retoma do
offset (Aula 3, p. 5–6). O RabbitMQ roteia mensagens por exchange para filas duráveis, com ack e
rejeição por mensagem e DLQ (Aula 5, p. 8–9).

## Decisão

Cada consumidor recebe os anúncios pelo broker que corresponde à sua responsabilidade:

| Item | Histórico — **Kafka** | Notificações — **RabbitMQ** |
| --- | --- | --- |
| Destino | tópico `hospital.consultas.eventos` | exchange `hospital.consultas` (topic) → fila `notificacao.consultas`, binding `consulta.*` |
| Chave / roteamento | chave `consultaId`: todos os anúncios de uma consulta na mesma partição | routing key `consulta.agendada`, `.reagendada`, `.cancelada`, `.realizada` |
| Configuração | 3 partições; réplica 1 no ambiente local; `cleanup.policy=compact` | fila e mensagens duráveis |
| Produtor | `acks=all`, `enable.idempotence=true` | *publisher confirms*, mensagem persistente |
| Consumidor | grupo `historico-service`; offset confirmado só depois do commit no banco | ack manual depois do processamento |
| Falha | 3 tentativas com espera crescente → `hospital.consultas.eventos.DLT` | 3 tentativas com espera crescente → `notificacao.consultas.dlq` via `hospital.consultas.dlx` (direct) |
| Inspeção (F6 FR-004) | interface web do Kafka (porta 8090) | painel do RabbitMQ (porta 15672) |

O tópico é **compactado**: como cada anúncio carrega o estado completo da consulta (F2 FR-009), o
tópico guarda ao menos o último anúncio de cada consulta, que é exatamente o que o histórico mantém.
Para reconstruir o banco do histórico basta voltar o offset do grupo ao início (F5 FR-017).

A publicação sai da caixa de saída do agendamento (ADR-009), **com uma entrega por canal**:
`evento_publicado` guarda o fato uma vez; `evento_entrega` guarda uma linha por `(evento_id, canal)`,
e cada canal tem a sua varredura. Um broker fora do ar não segura o outro.

No agendamento a escolha fica inteira na infraestrutura (ADR-002): o caso de uso registra o anúncio
pela porta `IAnuncioGateway` e não sabe que há brokers; a infraestrutura tem um publicador para cada
canal (`AnuncioPublisherKafka` e `AnuncioPublisherRabbit`).

Cada serviço declara o que consome — o histórico, o tópico e o DLT como `NewTopic`; as notificações, a
fila, o binding, a DLX e a DLQ como `@Bean` —, e o agendamento declara só a exchange. Nenhum serviço
conhece a fila de outro.

O Kafka roda em modo **KRaft**, sem ZooKeeper (Aula 3, p. 6–7), com um broker no ambiente local.

## Alternativas consideradas

**RabbitMQ para os dois.** Mais simples de operar, mas deixa o histórico sem ordem garantida e sem
reconstrução: o banco dele seria a única cópia de uma projeção que não se refaz.

**Kafka para os dois.** Recusada: no Kafka, a espera entre tentativas de uma mensagem segura a
partição inteira, e todas as consultas daquela partição atrasam junto. No histórico a espera é curta;
nas notificações a falha típica (SMTP) dura minutos. O ack individual e a DLQ do RabbitMQ são o que a
F4 pede, e no Kafka teriam de ser construídos à mão.

**Publicar só no Kafka e repassar para o RabbitMQ.** Recusada: um serviço a mais só para copiar
mensagens, e um ponto a mais de falha entre o agendamento e o aviso ao paciente.

**Captura de mudanças do banco (Debezium) no lugar da varredura.** Recusada pelo custo operacional
num projeto acadêmico; a varredura da caixa de saída já garante a entrega.

**Chamada síncrona entre os serviços (REST ou gRPC).** Recusada: acoplaria a disponibilidade do
agendamento à dos outros dois, o que o enunciado e o ADR-001 proíbem.

## Consequências

- A ordem por consulta é garantida pelo broker; o descarte por versão (F5 FR-012) fica como defesa
  contra republicação.
- O banco do histórico é uma projeção reconstruível a partir do tópico compactado.
- A consistência entre os serviços é **eventual** (ADR-008): o Kafka não torna o histórico síncrono;
  garante que ele sempre consiga alcançar o estado certo.
- O requisito explícito do enunciado — avisar o paciente quando a consulta é criada ou editada —
  usa o RabbitMQ, com ack, retry e DLQ nativos.
- A entrega é "pelo menos uma vez" nos dois canais: filas, tópico e mensagens duráveis, e
  consumidores idempotentes (ADR-010).
- Custo aceito: dois brokers no ambiente local, com as suas interfaces, duas bibliotecas de
  mensageria no agendamento (só na infraestrutura) e a justificativa, no README, de usar as duas
  ferramentas que o enunciado oferece como alternativa.

## Referências

- Fase 3, Comunicação Assíncrona com Kafka e RabbitMQ:
  [Aula 1 — Fundamentos de Mensageria](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-01-fundamentos-de-mensageria.pdf) (p. 5–9: persistência e fila como *buffer*);
  [Aula 2 — Introdução ao Kafka](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-02-introducao-ao-kafka.pdf) (p. 8: *consumer groups*);
  [Aula 3 — Produzindo e Consumindo com Kafka](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (p. 5: partições e ordem; p. 6: offset; p. 6–7: KRaft);
  [Aula 4 — Introdução ao RabbitMQ](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-04-introducao-ao-rabbitmq.pdf) (p. 7: filas duráveis);
  [Aula 5 — Implementação Prática com RabbitMQ](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) (p. 8: exchange *topic*, ack e rejeição; p. 9: DLQ).
- Fase 2, Spring Data: [Aula 5 — Cassandra](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-05-integracao-com-nosql-cassandra.pdf), alternativa considerada para o banco do histórico.
- Kleppmann, *Designing Data-Intensive Applications*, cap. 11 (logs particionados e compactação);
  Hohpe e Woolf, *Enterprise Integration Patterns* (*Guaranteed Delivery*, *Dead Letter Channel*).
