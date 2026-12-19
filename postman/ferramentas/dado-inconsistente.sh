#!/usr/bin/env sh
# Cria ou remove, no banco local do agendamento, um usuário de perfil MEDICO vinculado a um
# cadastro de PACIENTE. É o dado incoerente da F1 FR-013: o banco aceita (um vínculo só), mas o
# agendamento recusa emitir o token e responde 500 dados-inconsistentes.
#
# Uso: sh postman/ferramentas/dado-inconsistente.sh criar|remover
# Login: medico.inconsistente, com a mesma senha do dr.house (o hash é copiado dele).
# Só para o ambiente local do docker compose; nunca rode contra outro banco.
set -eu

acao="${1:-}"
psql() { docker compose exec -T db-agendamento psql -q -v ON_ERROR_STOP=1 -U "${DB_USER:-app}" -d agendamento; }

remover() {
  psql <<'SQL'
DELETE FROM usuario WHERE id = 'f0000000-0000-4000-8000-000000000002';
DELETE FROM paciente WHERE id = 'f0000000-0000-4000-8000-000000000001';
SQL
}

case "$acao" in
  criar)
    remover
    psql <<'SQL'
INSERT INTO paciente (id, nome, cpf, data_nascimento, telefone, email, created_at, last_updated_at, created_by, last_updated_by)
VALUES ('f0000000-0000-4000-8000-000000000001', 'Paciente do cenário inconsistente', '11144477735', '1990-01-01',
        NULL, NULL, now(), now(), 'collection-postman', 'collection-postman');
INSERT INTO usuario (id, login, senha_hash, paciente_id, medico_id, enfermeiro_id, created_at, last_updated_at, created_by, last_updated_by)
SELECT 'f0000000-0000-4000-8000-000000000002', 'medico.inconsistente', senha_hash,
       'f0000000-0000-4000-8000-000000000001', NULL, NULL, now(), now(), 'collection-postman', 'collection-postman'
FROM usuario WHERE login = 'dr.house';
INSERT INTO usuario_perfil (usuario_id, perfil_id)
SELECT 'f0000000-0000-4000-8000-000000000002', id FROM perfil WHERE nome = 'ROLE_MEDICO';
SQL
    echo "medico.inconsistente criado (MEDICO vinculado a um paciente)." ;;
  remover)
    remover
    echo "medico.inconsistente removido." ;;
  *)
    echo "Uso: $0 criar|remover" >&2
    exit 2 ;;
esac
