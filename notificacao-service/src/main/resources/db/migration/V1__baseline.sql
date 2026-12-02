-- notificacao-service — baseline do Flyway (Sprint 0).
--
-- Esta migracao existe para estabelecer a linha de base do schema sem criar nenhuma
-- tabela: na Sprint 0 os servicos sobem vazios, por exigencia do Principio I da
-- constituicao (nenhum codigo de producao antes da spec que o implementa).
--
-- As tabelas de dominio entram nas migracoes das suas proprias sprints:
--   NADA. Este servico deixou de ser relacional: o banco dele e MongoDB (ADR-012),
--   e o schema passa a ser changelog Mongock. Este arquivo, e a dependencia do
--   Flyway neste modulo, saem na Sprint 3.
--   Schema das colecoes: docs/db/notificacao-mongodb.md

SELECT 1;
