# ADR-017 — Collection e prints do Postman ao fim de cada sprint

- **Status**: Aceita
- **Data**: 2026-12-19
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** ao fim de cada sprint, a pasta `postman/` tem uma requisição por situação de cada endpoint disponível, com verificações automáticas, e um print de cada resposta, tirado da execução real da collection.

## Contexto

O enunciado pede, entre os entregáveis, "collections do Postman (ou similar) para testar os
endpoints da API e facilitar a validação das funcionalidades". O roadmap deixava a collection
para a Sprint 6, e a F6 (FR-006, FR-007) descreve a sua forma final.

Esperar a última sprint tem dois custos:

- o avaliador e o próprio autor não têm como validar à mão o que cada sprint entregou;
- a collection, escrita de uma vez no fim, tende a cobrir só o caminho feliz.

Na Sprint 1, montar a collection antes da hora foi o que revelou o 403 errado da rota do token
([ADR-016](ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)).

Prints tirados à mão no Postman envelhecem a cada mudança, não mostram se as verificações
passaram e costumam expor tokens e senhas.

## Decisão

A pasta `postman/` é mantida a cada sprint, e uma sprint só fecha com ela em dia:

1. **Collection** (`hospital.postman_collection.json`, formato v2.1) e **ambiente**
   (`local.postman_environment.json`). Cada endpoint disponível tem uma requisição por
   situação: cada sucesso, por perfil, e cada recusa. São as mesmas situações da matriz do
   ADR-016 que se alcançam por HTTP. A estrutura segue a F6: pastas "0. Autenticação", uma
   por perfil, "4. Cenários negativos" e as de preparo e operação. Cada requisição traz
   verificações automáticas de status, tipo do `ProblemDetail` e cabeçalhos, e guarda no
   ambiente o que as seguintes usam (FR-007).
2. **Execução.** `postman/ferramentas/executar.sh` roda a collection inteira pelo Newman (CLI
   do Postman) contra o compose recém-subido, prepara o que a situação exige (token expirado,
   dado incoerente) e desfaz o preparo no fim. Ela MUST passar 100% duas vezes seguidas, o que
   prova que não depende de estado deixado pela execução anterior.
3. **Prints.** `postman/ferramentas/gerar-prints.py` gera um PNG por requisição a partir do
   relatório dessa execução. Cada print mostra a requisição, a resposta e o resultado das
   verificações, com a senha e o meio dos tokens mascarados. Os prints da sprint anterior são
   substituídos; o histórico do Git guarda as versões passadas. `postman/prints/indice.md` lista
   cada print com a pasta, o status e as verificações.
4. **Roteiro** em `postman/README.md`: importar, a ordem das pastas, o preparo e as situações
   que ainda não se alcançam por HTTP, cada uma com o teste automatizado que a prova.

## Alternativas consideradas

**Collection só na Sprint 6, como previa o roadmap.** Recusada: deixa as sprints 1 a 5 sem
validação manual e acumula o trabalho no fim, quando o tempo é mais curto.

**Prints tirados à mão no Postman.** Recusada: não se reproduzem, envelhecem sem aviso, não
mostram as verificações e expõem credenciais. Os prints gerados vêm da execução real e se
refazem com um comando.

**Só o relatório HTML do Newman.** Recusada como entrega principal: um relatório único não dá
"um print por situação", e a página depende de bibliotecas externas para abrir. O relatório JSON
continua sendo a fonte dos prints, fora do Git (`postman/resultados/`).

## Consequências

- Regerar os prints exige Node.js (o `npx` baixa o Newman 6.2.3) e o Edge ou o Chrome em modo
  headless. Subir e usar o sistema não exige nenhum dos dois.
- Os prints são binários versionados, cerca de 2 MB na Sprint 1. O nome de cada arquivo é
  estável por situação, então a diferença entre sprints fica clara no Git.
- O item da collection na Sprint 6 vira a conferência final num Postman recém-instalado, sobre
  uma collection que já cresceu sprint a sprint.
- A definição de pronto da constituição ganha o item correspondente (emenda 2.1.0).

## Referências

- Enunciado da Fase 3, "Entregáveis e Fatores de Avaliação", item 4 ([`docs/desafio`](../desafio/)).
- Fase 2, Testes: [Aula 5 — Testes End-to-End](../referencias/aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-05-testes-end-to-end-e2e.pdf) (ponta a ponta pela collection).
- [F6](../../specs/006-operabilidade/spec.md), US2, FR-006 e FR-007; roadmap, seção [Collection Postman](../roadmap.md#collection-postman).
- [Newman](https://github.com/postmanlabs/newman), a CLI oficial do Postman.
