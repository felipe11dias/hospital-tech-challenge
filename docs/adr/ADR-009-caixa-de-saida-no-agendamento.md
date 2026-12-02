# ADR-009 — Caixa de saída transacional no agendamento

- **Status**: Aceita
- **Data**: 2026-11-25
- **Decisores**: Felipe Dias Mac Dowell

## Contexto

O requisito 4 do enunciado é curto e direto:

> O Serviço de agendamento deve enviar uma mensagem ao serviço de notificações quando uma
> consulta for criada ou editada.

O [ADR-004](ADR-004-publicar-apos-o-commit.md) resolveu metade do problema: o evento é publicado
somente depois do commit (`@TransactionalEventListener(phase = AFTER_COMMIT)`), de modo que o
sistema nunca anuncia um fato que não foi gravado.

A outra metade continuou aberta, e ela é a mais perigosa das duas. Entre o `COMMIT` e a chamada
ao broker existe uma janela em que o processo pode morrer, o RabbitMQ pode estar fora do ar ou a
conexão pode cair. Quando isso acontece, a consulta existe no banco, o paciente nunca recebe o
aviso, e **não há erro em lugar nenhum**: a transação do usuário já terminou com sucesso, e o
listener que falhou só deixa uma linha de log. O enunciado foi descumprido em silêncio.

A assimetria aparecia no próprio modelo de dados: o banco de notificações registra, em
`evento_processado`, tudo o que consumiu; o banco do agendamento não registrava nada do que
publicou. Não havia como responder "este agendamento chegou a virar mensagem?".

## Decisão

O banco do agendamento ganha uma **caixa de saída** (padrão *transactional outbox*), a tabela
`evento_publicado`:

| Coluna | Papel |
| --- | --- |
| `id` | É o `eventId` que viaja na mensagem — o mesmo que o consumidor usa para ser idempotente (F4 FR-008) |
| `tipo`, `consulta_id`, `versao` | Identificam o fato |
| `payload` (`jsonb`) | O anúncio inteiro, já montado, como vai para o broker |
| `ocorrido_em` | Instante do fato |
| `publicado_em`, `tentativas`, `status` | Controle da publicação |

A linha é gravada **na mesma transação** que cria ou altera a consulta. Ou os dois fatos existem,
ou nenhum dos dois. A publicação no RabbitMQ passa a ler daqui: o `AFTER_COMMIT` do ADR-004
continua sendo o caminho rápido (publica e marca `PUBLICADO`), e uma varredura periódica recolhe
o que ficou `PENDENTE` porque o caminho rápido falhou.

O ADR-004 é **complementado**, não substituído: continua valendo que nada é publicado antes do
commit. O que muda é que a publicação deixa de ser a única chance de o evento sair.

## Alternativas consideradas

**Só `@TransactionalEventListener(AFTER_COMMIT)`, como estava.** É o que o roadmap previa e
funciona em todas as demonstrações felizes. Recusada porque a falha que ela deixa passar é
exatamente a que o enunciado pede para não acontecer, e é silenciosa — o tipo de defeito que só
aparece quando alguém pergunta "por que esse paciente não foi avisado?".

**Publicar dentro da transação, antes do commit.** Elimina a janela, ao custo de poder anunciar
uma consulta que o `ROLLBACK` desfez em seguida. Troca uma falha silenciosa por outra pior, e
contraria o Princípio V.

**Confirmações do publisher (`publisher-confirms`) com retry em memória.** Reduz a janela, não a
fecha: o retry mora no processo, e um processo que morre leva o retry junto.

**Change Data Capture (Debezium lendo o WAL).** É a solução de maior garantia e a de maior custo:
mais um serviço de infraestrutura no `docker compose`, para um sistema de três microsserviços
didáticos. Desproporcional ao escopo.

## Consequências

- Passa a existir resposta para "este fato virou mensagem?", por consulta e por tipo: uma linha
  em `evento_publicado`, com `status` e `publicado_em`.
- A entrega continua sendo "pelo menos uma vez", e pode ficar **mais** repetida do que antes (o
  caminho rápido publica, falha ao marcar, a varredura publica de novo). Isso é tolerável
  justamente porque todo consumidor é idempotente por `eventId`
  ([ADR-005](ADR-005-consumidores-idempotentes.md)) — e é a razão de o `id` da caixa de saída ser
  o próprio `eventId`, e não uma chave nova.
- Passa a ser obrigatório um teste que grave a consulta, impeça a publicação e verifique que a
  linha ficou `PENDENTE` e que a varredura a publica depois.
- A tabela cresce indefinidamente, como `evento_processado`. Expurgo por idade fica registrado
  como melhoria, não como requisito deste escopo.
- `evento_publicado` e `evento_processado` passam a ser espelhos um do outro — um registra o que
  saiu, o outro o que entrou — e é por eles que se depura um aviso que não chegou.
