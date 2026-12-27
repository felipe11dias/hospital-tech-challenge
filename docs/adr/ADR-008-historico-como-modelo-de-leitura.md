# ADR-008 — Histórico como modelo de leitura alimentado por eventos (CQRS leve)

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** O histórico é uma cópia de leitura em banco próprio, atualizada por upsert a partir dos anúncios e com descarte por versão; a consistência é eventual.

## Contexto

O histórico "armazena o histórico de consultas e disponibiliza dados via GraphQL". O agendamento
é o dono das consultas (ADR-001). A pergunta é como o histórico obtém os dados sem ler o banco do
agendamento (Princípio IV) e sem chamá-lo a cada consulta.

## Decisão

O histórico é um **modelo de leitura**: consome os anúncios do tópico Kafka
`hospital.consultas.eventos`, compactado e com a consulta como chave (ADR-006), e mantém, no **seu próprio banco PostgreSQL**, três tabelas
desenhadas para as queries da F5: `consulta_historico`, `paciente_historico` e
`medico_historico` (modelo em [`docs/db/`](../db/README.md)).

- A atualização é **upsert pela identificação da consulta**: uma linha por consulta, qualquer
  que seja o número de anúncios.
- Anúncio com `versao` **menor ou igual** à registrada é descartado: tolera chegada fora de ordem
  e entrega repetida sem tabela de deduplicação (ADR-010).
- O histórico **não tem mutation** e **não escreve** dado de negócio por API (ADR-005). As
  observações clínicas chegam no anúncio de consulta realizada, porque o atendimento é registrado
  no agendamento (ADR-011).

## Alternativas consideradas

**Histórico consultando o agendamento por REST ou gRPC a cada pedido.** Recusada: o histórico
cairia junto com o agendamento, e cada query geraria chamadas em cascata.

**Histórico lendo direto o banco do agendamento.** Recusada: viola o Princípio IV; dois serviços
acoplados pelo schema são um monólito distribuído.

**Histórico como dono do prontuário** (atendimento registrado nele). Recusada
(ADR-011): duas fontes de verdade para o status REALIZADA.

## Consequências

- O histórico responde mesmo com o agendamento fora do ar, e o modelo pode ser desnormalizado
  para a leitura.
- A consistência é **eventual**: declarada na F5 e no README.
- O anúncio precisa carregar tudo o que o histórico exibe (event-carried state transfer):
  paciente, médico (com especialidade), status, motivo, observações, motivo do cancelamento e
  quem registrou.
- `versao` no anúncio é requisito de contrato, não um extra.
- O banco do histórico é descartável e reconstruível a partir de anúncios reenviados.

## Referências

- Fase 2: [Spring Data, Aula 6 — Teorema CAP](../referencias/aulas/fase-2/02-spring-data-jpa-sql-e-nosql/aula-06-introducao-ao-teorema-cap.pdf) (p. 7–9: consistência eventual); [Modelagem, Aula 2](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf) (p. 5–6: desnormalização intencional).
- Fase 3: [Arquitetura Distribuída, Aula 1](../referencias/aulas/fase-3/03-arquitetura-de-sistemas-distribuidos-e-resiliencia/aula-01-conceitos-basicos-de-arquitetura-distribuida.pdf) (p. 17); [Mensageria, Aula 3](../referencias/aulas/fase-3/04-comunicacao-assincrona-com-kafka-e-rabbitmq/aula-03-produzindo-e-consumindo-mensagens-com-kafka.pdf) (p. 5–6).
- Richardson, *Microservices Patterns*, cap. 7 (CQRS); Fowler, "CQRS".
