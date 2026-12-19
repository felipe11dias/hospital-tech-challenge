# Arquitetura — um documento por serviço

Cada serviço tem uma arquitetura escolhida para o problema que resolve, e não a mesma para
todos. O porquê de cada escolha está nos ADRs; aqui está o **como**, para quem vai escrever o
`plan.md` ou revisar o código.

| Serviço | Arquitetura | Documento | Decisão | Referência de código |
| --- | --- | --- | --- | --- |
| `agendamento-service` | Arquitetura Limpa | [agendamento-arquitetura-limpa.md](agendamento-arquitetura-limpa.md) | [ADR-002](../adr/ADR-002-arquitetura-limpa-no-agendamento.md) | [`postech-fase2-restaurantes-app`](https://github.com/felipe11dias/postech-fase2-restaurantes-app) |
| `historico-service` | Camadas, com GraphQL | [historico-camadas.md](historico-camadas.md) | [ADR-003](../adr/ADR-003-camadas-no-historico.md) | [`postech-restaurantes-app/fase-01/camadas`](https://github.com/felipe11dias/postech-restaurantes-app/tree/main/fase-01/camadas/restaurantes) |
| `notificacao-service` | Camadas, sem API | [notificacao-camadas.md](notificacao-camadas.md) | [ADR-004](../adr/ADR-004-camadas-no-notificacoes.md) | idem |

O que liga os três — banco por serviço, eventos, token — está no [roadmap](../roadmap.md#arquitetura)
e no [DAS do sistema distribuído](../DAS/DAS-sistema-distribuido.md). Cada serviço tem também o seu
DAS, com a visão de fora para dentro, os diagramas C4 e a situação de cada parte:
[agendamento](../DAS/DAS-agendamento.md), [histórico](../DAS/DAS-historico.md) e
[notificações](../DAS/DAS-notificacoes.md).

## Estrutura de cada documento

As mesmas seis seções da documentação da referência, para que a comparação seja direta:

1. **O que as aulas ensinam** — resumo com aula e página, nunca transcrição.
2. **O que os autores dizem** — livro e capítulo.
3. **Como o serviço implementa** — pacotes e o fluxo de uma requisição.
4. **Padrões adotados e por quê.**
5. **Desvios conscientes** — onde o serviço difere da referência, e a razão.
6. **Como o build verifica** — as regras ArchUnit e os testes que impedem a regressão.

## Sobre as fontes

- As aulas das **Fases 1, 2 e 3** estão em [`docs/referencias/aulas`](../referencias/README.md#aulas)
  e são citadas por fase, disciplina, aula e página. Os projetos de referência estão em
  [`docs/referencias/projetos`](../referencias/README.md#projetos-de-referência).
- Os pacotes descritos aqui já existem nos três módulos, com um `package-info` cada, e as regras da
  seção 6 de cada documento já rodam em `mvn verify`. As classes chegam sprint a sprint (as da F1
  existem desde a Sprint 1); quando
  ele divergir deste texto, o documento muda no mesmo commit (definição de pronto da constituição).
