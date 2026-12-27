# ADR-013 — Identidade: perfis por tabela de papéis, cadastro por tipo de pessoa e autoria por referência

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** Um perfil por usuário em tabela de papéis, um cadastro por tipo de pessoa, e a autoria das escritas por referência ao usuário, não por texto.

## Contexto

A F1 exige perfil único por usuário (FR-001) e que cada usuário aponte para exatamente um
cadastro de pessoa (FR-013). O enunciado nomeia três tipos de usuário — médicos, enfermeiros e
pacientes — e o "enfermeiros podem registrar consultas" precisa deixar rastro. O banco que guarda
tudo isso é o do agendamento, o único serviço que conhece usuários (ADR-001).

## Decisão

No banco `agendamento`:

- **Perfil por tabela de papéis** (`perfil` + `usuario_perfil`), como no projeto de referência
  da Fase 1 (`roles` + `user_roles`). O perfil único é um **índice único** em
  `usuario_perfil.usuario_id`, não uma coluna enum: a restrição é de escopo, e liberar acúmulo
  de papéis no futuro é apagar um índice. `perfil.nome` guarda a authority com prefixo
  (`ROLE_MEDICO`); o claim `roles` do token vai sem prefixo (ADR-007).
- **Cadastro próprio por tipo de pessoa**: `paciente` (nome, CPF, data de nascimento, telefone,
  e-mail opcional), `medico` (nome, CRM, especialidade) e `enfermeiro` (nome, COREN).
- **`usuario` aponta para exatamente um cadastro**, por três vínculos anuláveis e únicos, com
  `CHECK (num_nonnulls(paciente_id, medico_id, enfermeiro_id) = 1)`. `usuario` não tem nome:
  o nome vem do cadastro apontado.
- **Autoria é referência**: `consulta.registrado_por_usuario_id` e
  `consulta.cancelado_por_usuario_id` apontam para `usuario`; `atendimento.medico_id` aponta para
  `medico`. O anúncio leva `registradoPor` (identificação, nome e perfil) para o histórico exibir.

Na Arquitetura Limpa (ADR-002), essas tabelas são `*JpaEntity` em
`infrastructure/persistence/jpa/{usuario,pessoa}`; as entidades de domínio (`Usuario`,
`Paciente`, `Medico`, `Enfermeiro`) não carregam anotação nenhuma e validam CPF, CRM e COREN como
objetos de valor.

## Alternativas consideradas

**Coluna `perfil` com `CHECK` em `usuario`.** A forma mais curta; recusada porque congela no
schema uma decisão de escopo e diverge da referência que o avaliador conhece.

**Cadastro único "pessoa" com coluna de tipo.** Recusada: médico, enfermeiro e paciente têm
documentos e campos diferentes, e a tabela única encheria de colunas anuláveis.

**Autoria como texto (`created_by` com o login).** Recusada: é cópia, não referência, e o
histórico não conseguiria mostrar o nome e o perfil de quem agendou.

## Consequências

- O modelo de autorização é reconhecível para quem leu a fase anterior.
- A coerência "perfil PACIENTE exige `paciente_id`" fica no caso de uso de emissão do token
  (erro de dados inconsistentes, F1), não em trigger.
- O modelo detalhado está em [`docs/db/`](../db/README.md), versão v1.

## Referências

- Fase 3, Segurança: [Aula 1](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-01-fundamentos-de-seguranca-em-aplicacoes.pdf) (p. 19–29: usuário e papéis em tabelas, `UserDetailsService`)
- Fase 2, Modelagem: [Aula 2](../referencias/aulas/fase-2/01-modelagem-de-banco-de-dados/aula-02-modelagem-relacional.pdf) (p. 6: chave estrangeira; p. 23: integridade referencial)
- Projeto de referência: [`postech-restaurantes-app/fase-01/camadas`](../referencias/projetos/postech-restaurantes-app/fase-01/camadas/restaurantes/README.md) (`roles` + `user_roles`).
