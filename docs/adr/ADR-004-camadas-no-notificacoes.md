# ADR-004 — Camadas, sem API de negócio, no serviço de notificações

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O serviço de notificações usa camadas, sem API de negócio: o listener e o agendador delegam ao service; 12 regras ArchUnit provam isso em build.

## Contexto

A concepção fixou a Arquitetura Limpa para o agendamento (ADR-002) e a arquitetura em camadas para o
histórico (ADR-003). O notificações não foi citado, e precisa de uma decisão própria.

O serviço não tem API de negócio: a entrada é uma fila e um relógio; a saída é um e-mail. As
regras dele são de **processamento confiável** — idempotência, lembrete único por consulta,
reivindicação atômica do vencido, retry, DLQ e degradação quando o SMTP cai —, e quase todas
estão no banco (índices do MongoDB, ADR-015) e na configuração do broker, não em invariantes de
domínio.

## Decisão

O `notificacao-service` é construído em **camadas**, o mesmo estilo do histórico, sem o "V":

```
br.com.fiap.hospital.notificacao
├── messaging    ConsultaAnuncioListener (@RabbitListener) — fino: delega ao service
├── scheduler    LembreteScheduler (@Scheduled a cada minuto) — fino: delega ao service
├── service      NotificacaoService (anúncio → notificações), EnvioService (reivindica e envia)
├── repository   NotificacaoRepository, EventoProcessadoRepository (Spring Data MongoDB)
├── document     Notificacao, EventoProcessado (@Document)
├── mail         EmailSender (JavaMailSender + Resilience4j) e o texto de cada tipo
├── dto          ConsultaAnuncio (contrato duplicado, Princípio IV)
├── migration    changelogs Mongock (validador $jsonSchema, índices, TTL)
└── config       RabbitConfig (fila, binding, DLQ, retry), MongoConfig
```

Regras ArchUnit: `messaging` e `scheduler` → `service` → `repository`; `messaging` e
`scheduler` não acessam `repository`; `mail` não acessa `repository`; `document` não depende de
nenhum outro pacote do projeto; `repository` só interfaces.

## Alternativas consideradas

**Arquitetura Limpa.** Recusada: as garantias do serviço moram nos índices e na reivindicação
atômica do MongoDB, que são detalhes de infraestrutura por definição. Isolá-las atrás de portas
esconderia exatamente o que a F4 precisa demonstrar, e multiplicaria classes sem regra de
domínio a proteger.

**Tudo no listener** (consumir, gravar e enviar no mesmo método). Recusada: o envio de e-mail
dentro do consumo faz uma falha de SMTP reprocessar a mensagem e enviar de novo — o defeito que a
notificação tipada com status existe para impedir (ADR-014).

## Consequências

- Os três serviços passam a ter, cada um, uma arquitetura declarada e verificada: o Princípio VI
  da constituição não tem exceção.
- O notificações não expõe endpoint de negócio; a F6 cobre só o Actuator dele.
- O documento [`docs/arquitetura/notificacao-camadas.md`](../arquitetura/notificacao-camadas.md)
  descreve os pacotes e as regras.

## Referências

- Fase 1, Spring MVC: [Aula 4](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-04-desenvolvimento-de-apis-restful-com-spring-mvc.pdf) (p. 4)
- Fase 3, Resiliência: [Aula 2](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-02-padroes-de-resiliencia.pdf) (p. 7: circuit breaker; p. 10: timeout); [Aula 3 — Resilience4j](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-03-implementacao-de-resiliencia-em-java.pdf) (p. 6–13).
- Fase 3, Mensageria: [Aula 5 — RabbitMQ](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-05-implementacao-pratica-com-rabbitmq.pdf) (p. 8: ack e rejeição; p. 9: DLQ)
- Fase 2: [Spring Data, Aula 4 — MongoDB](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-04-integracao-com-nosql-mongodb.pdf) (p. 8–15)
- Projeto de referência: [`postech-restaurantes-app/fase-01/camadas`](../referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/README.md).
- Nygard, *Release It!*; Hohpe e Woolf, *Enterprise Integration Patterns*.
