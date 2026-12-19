# Aderência ao enunciado

**Situação em 2026-12-19, ao fim da Sprint 1.** Este documento compara cada requisito e cada
entregável do [enunciado da Fase 3](../desafio/) com o que o repositório entrega hoje, com a
evidência de cada item. Ele é atualizado a cada sprint, junto com a collection
([ADR-017](../adr/ADR-017-collection-e-prints-do-postman-ao-fim-de-cada-sprint.md)).

Legenda:

- 🟢 **atendido** — existe, foi testado no ambiente real e tem teste automatizado;
- 🟡 **parcial** — a base existe, e o restante tem sprint marcada;
- 🔵 **planejado** — ainda não existe; a sprint está no [roadmap](../roadmap.md#roadmap-por-sprints).

## Resumo

A Sprint 1 cumpre o que o roadmap prometeu para ela:

- a autenticação do requisito 1;
- a regra de autorização por perfil, provada em build;
- os três serviços de pé no compose, cada um com o seu banco e os dois brokers;
- a collection do Postman, antecipada da Sprint 6.

Os requisitos 2 (consultas e GraphQL), 3 (as responsabilidades de cada serviço) e 4 (mensagens
entre os serviços) ainda não existem como funcionalidade. Eles estão marcados para as Sprints 2
a 4, como previsto. Nada do que existe contraria o enunciado. Restam duas interpretações para
confirmar com o professor, listadas no fim.

A validação de ponta a ponta encontrou e corrigiu duas respostas erradas, o 405 e o 404
([relatório da Sprint 1, seção 8](../sprints/sprint-1-relatorio.md#8-validação-de-ponta-a-ponta)).

## Requisitos do sistema

| Requisito do enunciado | Situação | O que existe | Evidência | Falta |
| --- | --- | --- | --- | --- |
| 1. Autenticação com Spring Security, autenticação básica para cada tipo de usuário | 🟢 atendido | HTTP Basic em `POST /api/v1/auth/token`, trocado por um JWT RS256 de 1 hora; senhas em BCrypt; respostas iguais para senha errada e usuário inexistente | `AuthTokenIT`; prints [01](../../postman/prints/01-token-do-medico.png) a [03](../../postman/prints/03-token-da-paciente.png) e [41](../../postman/prints/41-token-com-senha-errada.png) a [45](../../postman/prints/45-get-na-rota-do-token.png) | — |
| 1. Níveis de acesso: médico vê e edita o histórico; enfermeiro registra consultas e acessa o histórico; paciente vê só as suas consultas | 🟡 parcial | Três perfis no token (`roles`) e, para o paciente, a identificação de paciente (`pacienteId`). A matriz está em `Permissoes`, com a leitura do [ADR-011](../adr/ADR-011-interpretacao-das-permissoes.md). O histórico verifica o token só com a chave pública | `PermissoesTest` (CA11 a CA13); `VerificacaoDoTokenIT`; prints [11](../../postman/prints/11-historico-aceita-o-token-do-medico.png) a [32](../../postman/prints/32-agendamento-aceita-o-token-da-paciente.png) | Aplicar a matriz nas rotas de consulta (Sprint 2) e no GraphQL, com a regra do paciente (Sprint 4) |
| 2. GraphQL para consultas flexíveis do histórico, como todos os atendimentos de um paciente ou só os futuros | 🔵 planejado | O histórico sobe com o seu banco e a segurança; o pacote GraphQL existe vazio | `HistoricoServiceApplicationIT` | Schema, `historicoPaciente` e `minhasConsultas` com filtro de período (F5, Sprint 4) |
| 2. Agendamento: médicos e enfermeiros registram e modificam consultas | 🔵 planejado | Cadastros de paciente, médico e enfermeiro na `V1`; autoria por usuário (`uid`) no token | `IdentidadeSchemaIT` | Domínio `Consulta`, REST com `ETag`/`If-Match` (F2, F3, Sprint 2) |
| 3. Serviço de agendamento, de notificações e de histórico (opcional), separados | 🟡 parcial | Três serviços Spring Boot, cada um com a sua arquitetura, a sua imagem e o seu banco, todos de pé no compose | 57 regras ArchUnit; `docker compose ps`; prints [61](../../postman/prints/61-agendamento-health.png) a [71](../../postman/prints/71-historico-prometheus.png) | As responsabilidades de negócio de cada um (Sprints 2 a 4) |
| 4. RabbitMQ ou Kafka; o agendamento avisa as notificações ao criar ou editar uma consulta, e elas enviam o lembrete | 🔵 planejado | RabbitMQ, Kafka, Kafka UI e Mailpit de pé no compose; o health das notificações mostra o RabbitMQ e o SMTP | print [66](../../postman/prints/66-notificacoes-health.png) | Caixa de saída e publicação (Sprint 2); consumo, e-mail e lembrete de 24 h (Sprint 3); histórico pelo Kafka (Sprint 4) |

## Entregáveis e fatores de avaliação

| Entregável | Situação | O que existe | Falta |
| --- | --- | --- | --- |
| 1. Funcionalidade: todos os requisitos; endpoints funcionando e com acesso seguro | 🟡 parcial | Os endpoints de hoje funcionam como descrito: 34 requisições e 122 verificações verdes, duas vezes seguidas, e 166 testes automatizados. Nenhum endpoint de negócio responde sem token | Os requisitos 2 a 4 (Sprints 2 a 4) |
| 2. Qualidade do código: boas práticas de Spring Boot, organização, nomes, modularização e documentação | 🟢 atendido | Spring Boot 4.2, Arquitetura Limpa no agendamento e camadas nos outros dois, provadas por 57 regras ArchUnit; erros em `ProblemDetail`; Javadoc nas classes; CI com build e varredura de segredos | Manter a cada sprint ([ADR-016](../adr/ADR-016-suite-de-testes-completa-ao-fim-de-cada-sprint.md)) |
| 3. Documentação: arquitetura, endpoints, configuração e execução | 🟢 atendido para o que existe | [README](../../README.md) com arquitetura, como rodar, usuários, endpoints e testes; [DAS](../DAS/DAS-sistema-distribuido.md), [ADRs](../adr/README.md), [C4](../c4/), [modelo de dados](../db/README.md) e Swagger UI | Os endpoints de consulta e o GraphQL, quando existirem |
| 4. Collections do Postman para testar os endpoints | 🟢 atendido para o que existe | [`postman/`](../../postman/README.md): collection, ambiente, 34 requisições com verificações, roteiro de preparo e um print por resposta | Crescer a cada sprint (ADR-017); conferência num Postman virgem na Sprint 6 |
| 5. Repositório aberto com o código-fonte | 🟢 atendido | GitHub público; CI verde no último merge da `main` | — |

## A confirmar com o professor

| Ponto | Leitura do projeto | Onde está | Prazo |
| --- | --- | --- | --- |
| O enunciado põe o "Serviço de Agendamento" sob a seção de GraphQL | GraphQL só no histórico, onde estão as consultas flexíveis; REST para os comandos do agendamento | [ADR-005](../adr/ADR-005-rest-no-agendamento-graphql-no-historico.md) | Antes da Sprint 2 |
| "RabbitMQ **ou** Kafka" | Os dois: RabbitMQ para as notificações e Kafka para o histórico, cada um onde se encaixa melhor | [ADR-006](../adr/ADR-006-kafka-no-historico-rabbitmq-nas-notificacoes.md) | Antes da Sprint 2 |
