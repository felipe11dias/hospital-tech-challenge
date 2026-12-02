# ADR-010 — Cadastro próprio por tipo de pessoa, e autoria por referência

- **Status**: Aceita
- **Data**: 2026-11-25
- **Decisores**: Felipe Dias Mac Dowell

## Contexto

O enunciado nomeia três tipos de usuário e dá a cada um um verbo:

> - Médicos: podem visualizar e editar o histórico de consultas.
> - **Enfermeiros: podem registrar consultas** e acessar o histórico.
> - Pacientes: podem visualizar apenas as suas consultas.

O modelo anterior tinha cadastro para dois deles — `paciente` e `medico` — e nenhum para o
terceiro. O enfermeiro existia só como uma linha em `perfil` (`ROLE_ENFERMEIRO`) e como um valor
de autorização. Duas consequências decorriam disso.

A primeira: o enfermeiro não tinha nome. Um usuário de perfil `ROLE_ENFERMEIRO` tinha `login` e
`senha_hash`, e um campo `nome` em `usuario` que não era o cadastro de ninguém — era texto solto,
uma quarta fonte de verdade ao lado de `paciente.nome` e `medico.nome`.

A segunda, mais grave: o verbo do enunciado não deixava rastro. A F2 FR-012 pede registrar quem
criou a consulta, e isso era atendido por `consulta.created_by varchar(60)` — uma **cópia do
texto do login**. Com uma coluna de texto não se faz junção, não se chega ao cadastro da pessoa,
e o registro apodrece no dia em que um login é renomeado. Pior: o anúncio publicado no RabbitMQ
não carregava autor nenhum, de modo que no serviço de histórico — justamente onde "enfermeiros
podem registrar consultas" ficaria visível para o avaliador — não havia como mostrar que foi um
enfermeiro quem agendou.

## Decisão

**Cada tipo de pessoa tem cadastro próprio.** Entra a tabela `enfermeiro` (`nome`, `coren`), ao
lado de `paciente` e `medico`. `medico` ganha `crm` e `paciente` ganha `cpf`, `data_nascimento` e
`telefone`: o enunciado abre falando em "gerenciamento do histórico de pacientes", e um paciente
identificado só por nome e e-mail não sustenta essa frase.

**`usuario` aponta para exatamente um cadastro de pessoa** (F1 FR-013), por três vínculos
anuláveis e únicos, com a exclusividade garantida no schema:

```sql
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_uma_pessoa
    CHECK (num_nonnulls(paciente_id, medico_id, enfermeiro_id) = 1);
```

**`usuario` perde a coluna `nome`.** O nome passa a vir do cadastro apontado, que é a sua única
fonte. É a mesma razão pela qual `usuario` nunca teve `email`.

**A autoria é referência, não texto.** `consulta.registrado_por_usuario_id` e
`consulta.cancelado_por_usuario_id` são chaves estrangeiras para `usuario`; `atendimento.medico_id`
é chave estrangeira para `medico`. Com isso, `consulta` deixa de ter `created_by` e
`last_updated_by`: seriam o mesmo fato com dois nomes e duas chances de divergir. O anúncio passa
a carregar `registradoPor` (identificação, nome e perfil), e o histórico guarda
`registrado_por_nome` para exibir.

As demais tabelas mantêm as quatro colunas de auditoria herdadas do projeto de referência, porque
nelas não existe uma autoria de domínio que as substitua.

## Alternativas consideradas

**Deixar o enfermeiro só como papel.** É o que o enunciado literalmente exige — ele não pede
cadastro de enfermeiro. Recusada porque deixa o modelo assimétrico sem motivo e torna
inverificável o único verbo que o enunciado dá ao enfermeiro: quem registrou a consulta fica como
texto, e o avaliador não tem como ver a diferença entre os perfis nos dados.

**Uma tabela `pessoa` única, com `tipo` e colunas condicionais.** Menos tabelas, e um só vínculo
em `usuario`. Recusada porque `crm`, `coren` e `cpf` passariam a ser colunas anuláveis cuja
obrigatoriedade dependeria do `tipo` — regra que o `CHECK` consegue escrever, mas que ninguém lê
no diagrama. Três tabelas pequenas dizem o que são; uma tabela larga com metade das colunas nulas
não diz.

**Herança por tabela (`profissional` + `medico`/`enfermeiro`).** Resolveria a parte comum, ao
custo de uma junção a mais em todo acesso e de um mapeamento JPA de herança — complexidade que só
se paga quando existe comportamento comum, e aqui não existe: médico tem agenda, enfermeiro não.

**Manter `created_by` como autoria.** Era o desenho anterior. Recusada: a F2 FR-012 pede
*registrar quem criou*, e uma cópia do login não permite chegar à pessoa nem sobrevive à
renomeação do login.

## Consequências

- O enunciado passa a ser verificável nos dados: dá para perguntar ao banco quais consultas um
  enfermeiro registrou, e a resposta vem por junção.
- Passa a ser obrigatório que a carga de demonstração da F1 crie, para cada usuário, o cadastro
  de pessoa correspondente — e não apenas o `usuario`.
- Passa a ser obrigatório um teste que tente criar usuário com dois vínculos, ou com nenhum, e
  verifique a recusa pelo `CHECK`: é o critério que prova a F1 FR-013.
- O anúncio publicado cresce (`registradoPor`), e quem alterar o contrato precisa alterá-lo nos
  três serviços, porque o Princípio IV proíbe compartilhar o `record` do evento.
- A coerência entre o perfil e o tipo do vínculo (`ROLE_PACIENTE` exige `paciente_id`) continua
  **fora** do banco: um `CHECK` não enxerga outra tabela, e a F1 já trata esse caso como erro de
  dados inconsistentes na emissão do token. Um trigger resolveria no schema, ao custo de esconder
  regra de negócio fora do código — recusado, como em [ADR-008](ADR-008-perfis-por-tabela-de-papeis.md).
