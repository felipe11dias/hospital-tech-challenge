# ADR-016 — Suíte de testes completa e verde ao fim de cada sprint

- **Status**: Aceita
- **Data**: 2026-12-19
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** nenhuma sprint fecha sem testes de unidade, de arquitetura e de integração para cada situação possível de cada funcionalidade entregue até ali, a nova e as anteriores, todos verdes no build local e no CI.

## Contexto

O Princípio II da constituição exige um teste por critério de aceite, e a definição de pronto
exige `mvn verify` verde. Isso não bastou na Sprint 1: os critérios CA1 a CA14 tinham teste, mas
o ensaio de ponta a ponta feito para a collection do Postman encontrou respostas que nenhum teste
cobria:

- um `GET` na rota do token respondia 403 "O seu perfil não permite esta operação", quando o
  certo é 405;
- a rota inexistente devolvia o texto interno do Spring ("No static resource …");
- as rotas abertas só no perfil `local` (Actuator, Swagger UI) não tinham teste, nem o Actuator
  das notificações.

Um critério de aceite descreve o comportamento pedido. Um endpoint, porém, tem mais respostas
possíveis do que critérios: os métodos errados, as rotas vizinhas, os perfis de execução, as
falhas de arranque. Cada sprint também acrescenta código que pode quebrar o que já existia.

O enunciado avalia "endpoints funcionando conforme descrito" e "acesso seguro e correto às
funcionalidades". Uma resposta errada sem teste é um defeito que o avaliador encontra antes do
projeto.

## Decisão

Ao fim de cada sprint, o código entregue MUST ter, para **cada situação possível** de **cada
funcionalidade entregue até ali**, as novas e as das sprints anteriores:

1. **Testes de unidade** do domínio, dos casos de uso e dos adaptadores, sem Spring (JUnit,
   AssertJ, dublês), para toda regra e todo ramo de decisão: a invariante cumprida e cada forma
   de violá-la.
2. **Testes de arquitetura** (ArchUnit) nos três módulos. Todas as regras existentes continuam
   valendo. Uma regra nova entra quando aparece um tipo novo de classe ou um confinamento novo
   (por exemplo, `@PreAuthorize` só em `*RestController`).
3. **Testes de integração** com o contexto Spring e a infraestrutura real (Testcontainers:
   PostgreSQL, MongoDB, Kafka e RabbitMQ, conforme o serviço) para cada resposta que o serviço
   pode dar: cada sucesso, cada recusa (status, tipo do `ProblemDetail` e cabeçalhos), cada
   perfil da matriz de permissões e cada condição de arranque.

"Situação possível" inclui, no mínimo:

- cada critério de aceite (Princípio II);
- cada caso de borda da spec;
- cada resposta distinta de cada endpoint (status e tipo de erro), inclusive método e rota
  errados;
- cada linha da matriz de permissões;
- cada comportamento que dependa do perfil de execução (`local` ou não);
- cada falha de arranque, como chave ausente ou dependência fora do ar.

A suíte só cresce: um teste sai junto com o requisito que ele prova, numa mudança de spec, nunca
para destravar o build.

**Verificação.** O relatório de cada sprint (`docs/sprints/sprint-<n>-relatorio.md`) traz:

- a **matriz de situações**, com cada situação, o teste automatizado que a prova e a sua
  camada;
- o total de testes por módulo e por nível, que nunca diminui sem motivo registrado.

`./mvnw verify` MUST passar localmente e no CI do merge na `main`. Uma falha de infraestrutura
do CI, como a falha de download que ocorreu no fechamento da Sprint 1, é reexecutada e
registrada, nunca ignorada.

Cada situação alcançável por HTTP também aparece na collection do Postman, com o seu print
([ADR-017](ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)). A collection
demonstra a situação; o teste automatizado a prova.

## Alternativas consideradas

**Manter só o teste por critério de aceite (Princípio II).** Recusada: a Sprint 1 mostrou que os
critérios não enumeram todas as respostas de um endpoint, e o defeito do 403 passou por eles.

**Meta de cobertura de linhas (por exemplo, JaCoCo com 80%).** Recusada como critério principal:
ela mede linhas executadas, não situações conferidas. O 403 da rota do token saía de código já
coberto. Pode entrar depois como sinal complementar, sem substituir a matriz.

**Testar de ponta a ponta só pela collection.** Recusada: a collection depende do compose de
pé, não roda no CI e não alcança situações como chave ausente ou broker fora do ar. Ela
complementa os testes automatizados, não os substitui.

## Consequências

- O `tasks.md` de cada funcionalidade lista as tarefas de teste por situação, não só por
  critério, e o `/speckit-analyze` confere essa cobertura.
- O build fica mais longo a cada sprint, porque os testes de integração sobem contêineres. Isso
  é aceito: o build completo levou cerca de dois minutos na Sprint 1.
- A Sprint 1 já cumpre esta decisão: entraram os testes do 405 na rota do token, do 404 no
  formato do projeto e das rotas do perfil `local` nos três serviços (124, 27 e 15 testes).
- A definição de pronto da constituição ganha o item correspondente (emenda 2.1.0).

## Referências

- Fase 2, Testes Unitários e de Integração:
  - [Aula 1](../referencias/aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-01-introducao-aos-testes-no-desenvolvimento-de-software.pdf) (base de testes);
  - [Aula 3](../referencias/aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-03-testes-unitarios-com-junit.pdf) (p. 4–7: unidade sem Spring);
  - [Aula 4](../referencias/aulas/fase-2/03-testes-unitarios-e-de-integracao/aula-04-testes-de-integracao.pdf) (p. 4–11: integração da API).
- Fase 3, Segurança: [Aula 5](../referencias/aulas/fase-3/01-seguranca-em-aplicacoes-java/aula-05-teste-de-seguranca-e-hardening.pdf) (p. 5–8: testes automatizados de autorização).
- [Constituição](../../.specify/memory/constitution.md), Princípios II e VI e a definição de pronto.
- [Relatório da Sprint 1](../sprints/sprint-1-relatorio.md), validação de ponta a ponta.
