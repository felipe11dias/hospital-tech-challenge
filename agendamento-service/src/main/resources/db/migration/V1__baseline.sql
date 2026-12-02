-- agendamento-service — baseline do Flyway (Sprint 0).
--
-- Esta migracao existe para estabelecer a linha de base do schema sem criar nenhuma
-- tabela: na Sprint 0 os servicos sobem vazios, por exigencia do Principio I da
-- constituicao (nenhum codigo de producao antes da spec que o implementa).
--
-- As tabelas de dominio entram nas migracoes das suas proprias sprints:
--   V2 — perfil, usuario, usuario_perfil, paciente, medico, enfermeiro (F1, Sprint 1)
--   V3 — consulta, atendimento (F2/F3, Sprint 2)
--   V4 — evento_publicado, a caixa de saida (F2/F3, Sprint 2 — ADR-009)

SELECT 1;
