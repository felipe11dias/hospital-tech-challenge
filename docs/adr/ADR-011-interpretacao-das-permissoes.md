# ADR-011 — Interpretação das permissões do enunciado

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** "Editar o histórico" é registrar o atendimento, exclusivo do médico, no agendamento; o paciente só vê as próprias consultas, pelo token.

## Contexto

O enunciado descreve os níveis de acesso em três linhas:

> - Médicos: podem visualizar e editar o histórico de consultas.
> - Enfermeiros: podem registrar consultas e acessar o histórico.
> - Pacientes: podem visualizar apenas as suas consultas.

E, na seção de GraphQL: "médicos e enfermeiros poderão registrar novas consultas e modificar
consultas existentes".

Duas ambiguidades mudam o comportamento e os testes: o que é "editar o histórico", e **em qual
serviço** isso acontece — pergunta que só surge porque o histórico agora é um serviço com banco
próprio (ADR-001).

## Decisão

| Expressão do enunciado | Leitura adotada | Perfis | Serviço |
| --- | --- | --- | --- |
| "registrar consultas" / "registrar novas consultas" | agendar | MEDICO, ENFERMEIRO | agendamento (REST) |
| "modificar consultas existentes" | remarcar, trocar o médico, cancelar | MEDICO, ENFERMEIRO | agendamento (REST) |
| "editar o histórico" | **registrar o atendimento**: observações clínicas e marcação de REALIZADA | **só MEDICO** | **agendamento** (REST), refletido no histórico pelo anúncio `consulta.realizada` |
| "visualizar / acessar o histórico" | consultar o histórico de qualquer paciente | MEDICO, ENFERMEIRO | histórico (GraphQL) |
| "visualizar apenas as suas consultas" | consultar só o próprio histórico, pelo `pacienteId` do token | PACIENTE | histórico (GraphQL) |

O registro clínico fica no agendamento por decisão explícita da concepção: o agendamento é o
único escritor de tudo o que muda o estado de uma consulta, e REALIZADA é um estado da consulta.
O histórico mostra a observação clínica porque o anúncio a carrega (ADR-008).

## Alternativas consideradas

**Registro clínico no histórico**, como mutation GraphQL exclusiva do médico. Tornaria literal a
frase "editar o histórico", mas o histórico passaria a escrever; o status REALIZADA teria dois
donos, e o agendamento precisaria consumir um evento de volta para impedir remarcar uma consulta
já atendida. Recusada: duas fontes de verdade e mensageria nos dois sentidos para um requisito
que o agendamento já atende sozinho.

**Leitura literal estrita** (enfermeiro só cria, nunca altera). Recusada: contradiz a seção do
enunciado que atribui a modificação a médicos **e** enfermeiros.

**Leitura ampla** (médico e enfermeiro editam tudo, inclusive observações). Recusada: apagaria a
única diferença entre os dois perfis, e o critério "níveis de acesso" exige diferença.

## Consequências

- MÉDICO e ENFERMEIRO têm uma diferença concreta e testável: só o médico registra atendimento
  (`F3_CA6_enfermeiroNaoRegistraAtendimento`).
- A observação clínica é escrita uma vez, junto da marcação de REALIZADA; corrigi-la depois está
  fora do escopo.
- Esta leitura MUST estar no README (F6), e a matriz de permissões da F1 é a fonte única dela —
  cada linha vira um teste.

## Referências

- Enunciado: [`docs/desafio/`](../desafio/).
- Fase 3, Segurança: [Aula 2](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-02-autenticacao-e-autorizacao.pdf) (p. 5–6: autenticação × autorização); [Aula 1](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (p. 19–29: RBAC).
