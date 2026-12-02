# ADR-008 — Perfis por tabela de papéis, com um perfil por usuário

- **Status**: Aceita
- **Data**: 2026-11-25
- **Decisores**: Felipe Dias Mac Dowell

## Contexto

A F1 ([`specs/001-autenticacao/spec.md`](../../specs/001-autenticacao/spec.md)) exige que cada
usuário tenha **exatamente um** perfil, dentre MEDICO, ENFERMEIRO e PACIENTE (FR-001). Lida
sozinha, a regra sugere a modelagem mais curta possível: uma coluna `perfil` em `usuario`, com
um `CHECK` nos três valores.

Duas coisas puxam na direção contrária.

A primeira é o domínio. Perfil único é uma decisão de **escopo**, registrada nas *Assumptions*
da própria F1 ("um usuário com dois perfis fica fora do escopo"), não uma verdade do hospital:
um médico que também é paciente da instituição é a situação normal, não a exceção. Uma coluna
enum transforma a simplificação de escopo em restrição de schema, e desfazê-la depois exige
migrar dados existentes.

A segunda é a consistência com o projeto de referência da fase anterior,
[postech-restaurantes-app](https://github.com/felipe11dias/postech-restaurantes-app/tree/main/fase-01/camadas/restaurantes),
que o avaliador conhece: lá a autorização é `users` + `roles` + `user_roles`, com os papéis
nomeados `ROLE_OWNER`, `ROLE_CUSTOMER` e `ROLE_ADMIN`, identificados por UUID e com colunas de
auditoria.

Há ainda um detalhe de contrato: o [ADR-002](ADR-002-jwt-stateless-emitido-pelo-agendamento.md)
fixa o claim `roles` do JWT **sem** prefixo (`roles: ["MEDICO"]`), enquanto o Spring Security
espera a authority **com** prefixo (`ROLE_MEDICO`) para que `hasRole('MEDICO')` funcione. O
modelo precisa escolher qual das duas formas é a persistida.

## Decisão

O perfil é uma **tabela de papéis** (`perfil`) ligada a `usuario` por uma **tabela associativa**
(`usuario_perfil`), reproduzindo a estrutura da referência com o vocabulário do domínio em
português.

O perfil único da F1 FR-001 é garantido por um **índice único em `usuario_perfil.usuario_id`**:

```sql
CREATE UNIQUE INDEX uk_usuario_perfil_usuario ON usuario_perfil (usuario_id);
```

A restrição fica onde ela de fato é — no escopo —, e não na estrutura. Liberar acúmulo de
papéis no futuro é apagar esse índice; nenhuma tabela muda e nenhum dado é migrado.

`perfil.nome` persiste a authority **com prefixo** (`ROLE_MEDICO`), como na referência: o
`UserDetailsService` lê a coluna e devolve a `GrantedAuthority` sem conversão. A remoção do
prefixo acontece na **emissão do token**, e a recolocação no conversor de authorities do
Resource Server, para honrar o contrato externo do ADR-002.

As três linhas de `perfil` entram por carga inicial na migração da F1 e não são criadas em
tempo de execução: o enunciado fixa os perfis e não existe cadastro de papéis.

## Alternativas consideradas

**Coluna `perfil` com `CHECK` em `usuario`.** A modelagem mais curta e a que o FR-001 sugere
literalmente. Recusada porque congela no schema uma decisão de escopo, diverge da referência
que o avaliador já conhece, e economiza uma tabela de três linhas — o ganho menor possível.

**Tipo `ENUM` nativo do PostgreSQL para o perfil.** Recusada pelo mesmo motivo pelo qual os
demais domínios fechados do modelo são `VARCHAR` + `CHECK`: alterar um tipo enum em produção é
migração de tipo, e o JPA (`@Enumerated(STRING)`) grava texto de qualquer forma.

**Tabela associativa sem o índice único, confiando só no serviço.** Recusada: a regra do FR-001
precisa de prova. Sem o índice, duas requisições simultâneas de carga ou um `INSERT` manual em
demonstração criam um usuário com dois perfis, e a autorização passa a depender de qual linha é
lida primeiro.

**Persistir `MEDICO` em `perfil.nome` e prefixar na leitura.** Alinharia o banco ao claim do
JWT, mas afastaria da referência e exigiria conversão no `UserDetailsService`, que é o caminho
quente de toda autenticação. Recusada: o prefixo é vocabulário do Spring Security, e é no banco
de autorização que ele pertence.

## Consequências

- O modelo de autorização fica reconhecível para quem leu o projeto da fase anterior: mesma
  estrutura, mesmos nomes de papel em `ROLE_*`, mesma auditoria.
- Passa a ser obrigatório que **toda** consulta de perfil use a junção `usuario` →
  `usuario_perfil` → `perfil`. O `UserDetailsService` carrega os papéis junto do usuário, em uma
  única consulta, para que a autenticação não faça duas idas ao banco.
- Passa a ser obrigatório que o teste da matriz de permissões cubra também a tentativa de dar
  dois perfis ao mesmo usuário: é o critério que prova o índice único.
- Fica registrado que `ROLE_` existe no banco e **não** existe no claim `roles`. Quem mexer na
  emissão do token ou no conversor de authorities precisa mexer nos dois lados; é a espécie de
  divergência que vira falha silenciosa de autorização.
- A coerência "perfil PACIENTE exige `paciente_id`" continua fora do banco: um `CHECK` não
  enxerga outra tabela, e a F1 já trata o caso como erro de dados inconsistentes na emissão do
  token. Um trigger resolveria no schema, ao custo de esconder regra de negócio fora do código —
  recusado.
