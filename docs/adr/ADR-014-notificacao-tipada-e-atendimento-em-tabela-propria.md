# ADR-014 — Notificação tipada, e o atendimento em tabela própria

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** A notificação tem tipo (confirmação, alteração, cancelamento, lembrete) e o atendimento clínico fica em tabela própria, separado da consulta.

## Contexto

Duas modelagens anteriores deixavam requisitos sem lugar para existir:

1. O notificações guardava só o **lembrete** de 24 horas. A confirmação imediata (F4 FR-002), o
   aviso de alteração e o de cancelamento não tinham registro, e ficavam fora das garantias de
   envio único, reenvio e registro de falha — inclusive do estado "sem destinatário" (F4 FR-013).
2. As **observações clínicas** eram uma coluna de `consulta`. A única escrita exclusiva do
   MÉDICO (ADR-011) ficava misturada aos campos que o ENFERMEIRO também altera.

## Decisão

**Notificação tipada** (banco do notificações, MongoDB — ADR-015): um documento por aviso, com
`tipo` em `CONFIRMACAO`, `ALTERACAO`, `CANCELAMENTO` e `LEMBRETE_24H`, `status` em `PENDENTE`,
`ENVIANDO`, `ENVIADA`, `CANCELADA`, `SEM_DESTINATARIO` e `FALHA`, contagem de tentativas e motivo
da última falha. "No máximo um pendente por consulta" vale **só para o lembrete**, por índice
único parcial. O envio nunca acontece dentro do consumo do anúncio: o consumidor grava, e quem
envia é quem reivindica a notificação (`PENDENTE` → `ENVIANDO`).

**Atendimento em tabela própria** (banco do agendamento): `atendimento` com `consulta_id` como
chave primária (no máximo um por consulta), `medico_id`, `observacoes` obrigatória e
`registrado_em`. Na Arquitetura Limpa, `Atendimento` é parte do agregado `Consulta` no domínio
— é `Consulta.registrarAtendimento(medico, observacoes)` que faz a transição para REALIZADA e
garante as invariantes.

## Alternativas consideradas

**Uma coleção por tipo de aviso.** Recusada: os quatro tipos têm o mesmo ciclo de envio; separar
duplicaria a reivindicação e o retry.

**Observações como coluna anulável de `consulta`.** Recusada: a exclusividade do médico ficaria
só no `@PreAuthorize`, invisível no schema.

## Consequências

- Os quatro avisos têm as mesmas garantias da F4 (envio único, reenvio, falha registrada).
- O schema mostra, sozinho, qual é a escrita exclusiva do médico.
- Schemas detalhados em [`docs/db/`](../db/README.md) e
  [`docs/db/notificacao-mongodb.md`](../db/notificacao-mongodb.md).

## Referências

- Fase 2, Modelagem: [Aula 2](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf) (p. 5–6); [Aula 4 — NoSQL](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-04-modelagem-para-nosql.pdf) (p. 4–7).
