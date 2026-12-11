# F2 — Plano de implementação

A base `0ce28d7` tem os três módulos Spring Boot 4.2, Flyway V1 e o endpoint GraphQL de sondagem. Os doze ADRs e os checklists de F2 e F3 foram revisados. O agendamento é o único escritor do agregado. Histórico e notificações têm bancos próprios e recebem o retrato da consulta por evento (ADR-001/003/005/012).

1. Aplicar V3 e V4 após a V2 de F1. Usar a chave de usuário como autoria, o índice único parcial de agenda e a outbox com um fato por consulta e versão (ADR-008/009/010/011).
2. Expor o SDL do roadmap. Resolver autoria pelo login do token RS256 e filtrar a leitura por titular para PACIENTE. Somente médicos e enfermeiros agendam (ADR-002/006).
3. Gravar consulta e evento na mesma transação. Publicar depois do commit, com confirmação do RabbitMQ, identificação estável e recuperação de pendências. A entrega é pelo menos uma vez (ADR-004/005/009).
4. Testar a API HTTP com os três perfis e sem autenticação. Conferir retornos, estado do banco, evento e rollback. A V2 e a emissão de JWT de F1 estão pendentes em main. Usar identidade de teste isolada até a integração.
