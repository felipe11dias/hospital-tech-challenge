# ADR-011 — Notificação tipada, e o atendimento em tabela própria

- **Status**: Aceita
- **Data**: 2026-11-25
- **Decisores**: Felipe Dias Mac Dowell

## Contexto

Duas tabelas do modelo anterior guardavam menos do que a spec correspondente exigia. As duas
falhas têm a mesma forma — um fato do enunciado sem linha no banco —, por isso ficam no mesmo
registro.

**O lembrete não era a única notificação.** A F4 FR-002 manda enviar um e-mail de **confirmação**
a cada consulta agendada ou reagendada, e a F4 FR-005 manda avisar o cancelamento. O modelo tinha
só a tabela `lembrete`, com `status` em (PENDENTE, ENVIADO, CANCELADO), desenhada para o aviso de
24 horas. A confirmação era, portanto, um envio sem registro — e tudo o que o serviço promete vale
apenas para o que está gravado: a FR-007 (enviar no máximo uma vez), a FR-012 (servidor de e-mail
fora do ar: continua pendente e é tentado de novo) e a FR-013 (paciente sem e-mail: registrar a
impossibilidade). Nenhuma dessas garantias alcançava a confirmação. E a FR-013 não tinha coluna
nenhuma onde escrever o motivo.

**O ato clínico não tinha lugar próprio.** O [ADR-006](ADR-006-interpretacao-das-permissoes.md)
decidiu que "editar o histórico", no enunciado, significa registrar observações clínicas e marcar
a consulta como REALIZADA, e que isso é **exclusivo do médico** — é a única diferença concreta
entre os perfis MEDICO e ENFERMEIRO. No modelo, essa decisão aparecia como uma coluna
`observacoes text` anulável no meio de `consulta`, indistinguível de `motivo`, que qualquer
enfermeiro preenche. A exclusividade existia só no `@PreAuthorize`.

## Decisão

**`lembrete` vira `notificacao`, com tipo.** Uma linha por aviso, para os quatro tipos:
`CONFIRMACAO`, `ALTERACAO`, `CANCELAMENTO` e `LEMBRETE_24H`. A tabela ganha `canal`,
`destinatario` (anulável), `tentativas` e `motivo_falha`, e o `status` ganha dois desfechos que
antes não existiam: `SEM_DESTINATARIO` (a F4 FR-013, que não é falha de infraestrutura) e `FALHA`
(tentativas esgotadas).

A restrição "no máximo um pendente por consulta" passa a valer **só para o lembrete**, e continua
sendo índice único parcial:

```sql
CREATE UNIQUE INDEX uk_notificacao_lembrete_pendente
    ON notificacao (consulta_id)
 WHERE tipo = 'LEMBRETE_24H' AND status = 'PENDENTE';
```

Os outros tipos são avisos pontuais: duas remarcações geram duas notificações de `ALTERACAO`, e
devem mesmo gerar.

**O atendimento vira tabela própria.** `atendimento` tem `consulta_id` como chave primária (logo,
no máximo um por consulta), `medico_id`, `observacoes` obrigatória e `registrado_em`. A coluna
`observacoes` sai de `consulta`.

## Alternativas consideradas

**Manter só o lembrete e enviar a confirmação direto, sem gravar.** É o desenho anterior.
Recusada porque deixa o aviso mais frequente do sistema fora de todas as garantias do serviço —
e porque, quando o servidor de e-mail estiver fora do ar na demonstração, o lembrete sobrevive e
a confirmação some.

**Uma tabela por tipo de notificação** (`confirmacao`, `lembrete`, `aviso_cancelamento`).
Recusada: quatro tabelas com as mesmas doze colunas e a mesma rotina de envio, para distinguir o
que uma coluna `tipo` já distingue. A varredura da FR-006 passaria a ser quatro consultas.

**Manter `observacoes` como coluna de `consulta`.** Uma coluna a menos de junção, e a F3 escreve
a observação uma vez só, junto da marcação de realizada. Recusada porque apaga do schema a única
distinção entre MEDICO e ENFERMEIRO que o enunciado faz questão de estabelecer: em tabela
separada, dá para ver quem escreve o quê sem abrir o código.

**Um prontuário completo** (diagnóstico, prescrição, evolução). Recusada: nenhum requisito pede,
e inventar campo clínico é inventar escopo. `atendimento` guarda exatamente o que a F3 FR-007
exige, e a tabela existe para o dia em que o prontuário for pedido.

## Consequências

- A confirmação da F4 FR-002 passa a ter as mesmas garantias do lembrete: reenviada quando o
  servidor de e-mail cai, enviada no máximo uma vez, e com motivo registrado quando não há
  destinatário.
- Passa a ser obrigatório um teste que processe um anúncio de consulta agendada para um paciente
  **sem e-mail** e verifique a linha em `SEM_DESTINATARIO` com `motivo_falha` preenchido — é o
  critério que prova a F4 FR-013.
- A varredura de envio (F4 FR-006) passa a ser uma só, por `(status, enviar_em)`, para todos os
  tipos; a confirmação nasce com `enviar_em` igual ao instante atual.
- Marcar uma consulta como REALIZADA passa a escrever em duas tabelas na mesma transação
  (`consulta.status` e `atendimento`), e o teste de concorrência da F3 FR-009 precisa cobrir isso.
- O anúncio de consulta realizada passa a carregar `observacoes`, sem o que a coluna
  `consulta_historico.observacoes` — exigida pela F5 FR-004 — não teria como ser preenchida, já
  que a F5 FR-010 proíbe o histórico de consultar o agendamento.
