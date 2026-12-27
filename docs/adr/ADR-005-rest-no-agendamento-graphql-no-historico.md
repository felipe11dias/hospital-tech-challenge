# ADR-005 — REST no agendamento, GraphQL somente no histórico

- **Status**: Aceita
- **Data**: 2026-12-16
- **Decisores**: Felipe Dias Mac Dowell

> **Em resumo:** Comandos de escrita no agendamento por REST, com `ETag`/`If-Match`; consultas flexíveis só no histórico, por GraphQL de leitura; gRPC não é usado.

## Contexto

O enunciado pede GraphQL para "consultas flexíveis sobre o histórico médico, como listar todos
os atendimentos de um paciente ou apenas as futuras", e atribui ao serviço de histórico a tarefa
de disponibilizar os dados "via GraphQL". No plano anterior, o agendamento também tinha
GraphQL — mutations `agendarConsulta`, `atualizarConsulta`, `cancelarConsulta`,
`registrarAtendimento` e a query `consulta(id)`.

Com a separação estrita (ADR-001), a pergunta é qual estilo cabe a cada lado: o agendamento só
recebe **comandos** de escrita sobre um recurso (a consulta); o histórico só responde a
**consultas** de formato variável.

## Decisão

**Agendamento expõe REST**, versionado em `/api/v1`, com erros em `ProblemDetail` (RFC 9457) e
documentação OpenAPI (springdoc):

| Método e rota | Operação | Perfis | Sucesso |
| --- | --- | --- | --- |
| `POST /api/v1/auth/token` (HTTP Basic) | obter token | todos | 200 |
| `POST /api/v1/consultas` | agendar | MEDICO, ENFERMEIRO | 201 + `Location` + `ETag` |
| `GET /api/v1/consultas/{id}` | ler o agregado (para obter a versão) | MEDICO, ENFERMEIRO | 200 + `ETag` |
| `PATCH /api/v1/consultas/{id}` | remarcar e/ou trocar o médico | MEDICO, ENFERMEIRO | 200 + `ETag` |
| `POST /api/v1/consultas/{id}/cancelamento` | cancelar | MEDICO, ENFERMEIRO | 200 + `ETag` |
| `POST /api/v1/consultas/{id}/atendimento` | registrar atendimento (→ REALIZADA) | MEDICO | 200 + `ETag` |

Controle de concorrência pelo próprio HTTP: toda resposta traz `ETag: "<versao>"`, e as três
operações sobre consulta existente exigem `If-Match`. Versão divergente → **412 Precondition
Failed**; cabeçalho ausente → **428 Precondition Required**. Os demais erros: 400 (validação),
401, 403, 404, 409 (conflito de agenda) e 422 (transição de status proibida).

Cancelamento e atendimento são **sub-recursos criados por `POST`**, e não `PATCH` de status:
cada um carrega dados próprios (motivo; observações) e corresponde a um fato de negócio com nome.

**Histórico expõe GraphQL**, schema-first, só com queries: `historicoPaciente`,
`minhasConsultas` e a resolução em lote do médico (`@BatchMapping`). Nenhuma mutation — o
histórico é alimentado por anúncios (ADR-008).

## Alternativas consideradas

**GraphQL nos dois serviços**, como no plano anterior. Recusada: o enunciado associa o GraphQL
ao histórico, e mutations no agendamento faziam o cliente falar GraphQL com o serviço de escrita
e com o de leitura, apagando a fronteira que o ADR-001 desenha. A flexibilidade de consulta, que
é o valor do GraphQL (Fase 3, GraphQL, Aula 3, p. 3), não se aplica a comandos.

**`PUT` com o recurso completo para remarcar.** Recusada: o cliente teria de reenviar paciente,
motivo e autor para mudar só a data; `PATCH` com os campos que mudam é o contrato honesto.

**Versão no corpo da requisição em vez de `If-Match`.** Funciona, mas reinventa o que o HTTP já
padroniza; com `ETag`/`If-Match` o controle otimista fica visível na collection e em qualquer
cliente HTTP.

**gRPC** (Fase 3, Aulas 1 e 2 de gRPC). Recusada: o gRPC brilha na chamada síncrona entre
serviços, com contrato binário e streaming; aqui não há chamada entre serviços (ADR-001), e o
cliente é o Postman, que o enunciado pede para testar endpoints.

## Consequências

- Cada serviço fala o estilo que corresponde à sua responsabilidade, e a collection Postman fica
  dividida do mesmo jeito: requisições REST para o agendamento, GraphQL para o histórico.
- A F3 FR-009 (edição concorrente) ganha um contrato de protocolo testável: 412 e 428.
- Um cliente que quer listar consultas vai ao histórico. A consistência é eventual (ADR-008), e
  isso é dito no README e na F5.
- O Swagger UI do agendamento e o GraphiQL do histórico são as duas ferramentas de exploração
  liberadas em perfil local (Princípio III).

## Referências

- Fase 1, Spring MVC: [Aula 3 — APIs RESTful](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-03-introducao-as-apis-restful.pdf) (p. 6–10); [Aula 5 — OpenAPI e versionamento](../referencias/aulas/fase-1/02-spring-mvc-apis-restful/aula-05-boas-praticas-e-manutencao.pdf) (p. 4–8).
- Fase 3, GraphQL e gRPC: [Aula 3](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-03-introducao-ao-graphql.pdf) (p. 5–9); [Aula 4](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-04-construindo-apis-com-graphql.pdf) (p. 5–6); [Aula 1 — gRPC](../referencias/aulas/fase-3/02-construindo-aplicacoes-com-grpc-e-graphql/aula-01-introducao-ao-grpc.pdf).
- Normas: [RFC 9110](../referencias/normas/rfc9110.txt) (HTTP, `ETag`, `If-Match`), [RFC 6585](../referencias/normas/rfc6585.txt) (428), [RFC 9457](../referencias/normas/rfc9457.txt) (`ProblemDetail`).
