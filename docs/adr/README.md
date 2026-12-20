# Registros de decisão de arquitetura (ADR)

Cada decisão de arquitetura deste projeto é registrada num arquivo numerado, com contexto,
decisão, alternativas e consequências. O Princípio VII da
[constituição](../../.specify/memory/constitution.md) é explícito: decisão sem ADR é decisão não
tomada.

## Decisões

| ADR | Decisão | Serviço | Status |
| --- | --- | --- | --- |
| [ADR-001](ADR-001-separacao-em-tres-servicos.md) | Três serviços, com as responsabilidades que o enunciado separa | todos | Aceita |
| [ADR-002](ADR-002-arquitetura-limpa-no-agendamento.md) | Arquitetura Limpa no agendamento | agendamento | Aceita |
| [ADR-003](ADR-003-camadas-no-historico.md) | Arquitetura em camadas, com GraphQL, no histórico | histórico | Aceita |
| [ADR-004](ADR-004-camadas-no-notificacoes.md) | Camadas, sem API de negócio, no notificações | notificações | Aceita |
| [ADR-005](ADR-005-rest-no-agendamento-graphql-no-historico.md) | REST no agendamento, GraphQL somente no histórico | agendamento, histórico | Aceita |
| [ADR-006](ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | Kafka para o histórico, RabbitMQ para as notificações | todos | Aceita |
| [ADR-007](ADR-007-jwt-rs256-emitido-pelo-agendamento.md) | JWT RS256 emitido pelo agendamento e verificado pelo histórico | agendamento, histórico | Aceita |
| [ADR-008](ADR-008-historico-como-modelo-de-leitura.md) | Histórico como modelo de leitura alimentado por eventos | histórico | Aceita |
| [ADR-009](ADR-009-caixa-de-saida-e-publicacao-apos-o-commit.md) | Caixa de saída transacional e publicação após o commit | agendamento | Aceita |
| [ADR-010](ADR-010-consumidores-idempotentes.md) | Consumidores idempotentes | notificações, histórico | Aceita |
| [ADR-011](ADR-011-interpretacao-das-permissoes.md) | Interpretação das permissões do enunciado | agendamento, histórico | Aceita |
| [ADR-012](ADR-012-spring-boot-4-2.md) | Spring Boot 4.2.0 e Java 21 | todos | Aceita |
| [ADR-013](ADR-013-identidade-perfis-e-cadastro-por-tipo-de-pessoa.md) | Identidade: perfis por tabela de papéis, cadastro por tipo de pessoa e autoria por referência | agendamento | Aceita |
| [ADR-014](ADR-014-notificacao-tipada-e-atendimento-em-tabela-propria.md) | Notificação tipada, e o atendimento em tabela própria | notificações, agendamento | Aceita |
| [ADR-015](ADR-015-banco-por-servico-e-mongodb-nas-notificacoes.md) | Um banco independente por serviço, e MongoDB nas notificações | todos | Aceita |
| [ADR-016](ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md) | Suíte de testes completa e verde ao fim de cada sprint | todos | Aceita |
| [ADR-017](ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md) | Collection e prints do Postman ao fim de cada sprint | todos | Aceita |
| [ADR-018](ADR-018-codigo-em-ingles.md) | Código em inglês; texto para pessoas em português | todos | Aceita |

## Referências

Cada ADR termina com uma seção **Referências** que aponta as aulas da Pós-Tech (fase, disciplina,
aula e página), os projetos de referência e as normas em que a decisão se apoia. Tudo está
guardado no repositório; o índice completo está em [`docs/referencias`](../referencias/README.md).

## Formato

Todo ADR abre com uma linha **Em resumo**, que basta para quem só precisa da decisão, e segue a mesma estrutura:

```markdown
# ADR-NNN — Título em uma linha

- **Status**: Proposta | Aceita | Substituída por ADR-MMM
- **Data**: AAAA-MM-DD
- **Decisores**: quem decidiu

> **Em resumo:** a decisão em uma frase.

## Contexto
O que forçou a decisão: restrição, requisito do enunciado ou problema observado.

## Decisão
O que foi decidido, na voz ativa e no presente.

## Alternativas consideradas
O que mais estava na mesa e por que foi recusado.

## Consequências
O que fica mais fácil, o que fica mais difícil e o que passa a ser obrigatório por causa disso.

## Referências
Aulas, projetos de referência e normas que fundamentam a decisão.
```

Um ADR aceito nunca é editado para mudar a decisão: ele é marcado como substituído e um novo ADR é
escrito, com o motivo no contexto.
