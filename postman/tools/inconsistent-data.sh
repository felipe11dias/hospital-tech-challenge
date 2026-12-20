#!/usr/bin/env sh
# Cria ou remove, no banco local do agendamento, um usuário de perfil DOCTOR vinculado a um
# cadastro de paciente. É o dado incoerente da F1 FR-013: o banco aceita (um vínculo só), mas o
# agendamento recusa emitir o token e responde 500 inconsistent-data.
#
# Uso: sh postman/tools/inconsistent-data.sh create|remove
# Login: medico.inconsistente, com a mesma senha do dr.house (o hash é copiado dele).
# Só para o ambiente local do docker compose; nunca rode contra outro banco.
set -eu

action="${1:-}"
psql() { docker compose exec -T db-scheduling psql -q -v ON_ERROR_STOP=1 -U "${DB_USER:-app}" -d scheduling; }

remove() {
  psql <<'SQL'
DELETE FROM user_account WHERE id = 'f0000000-0000-4000-8000-000000000002';
DELETE FROM patient WHERE id = 'f0000000-0000-4000-8000-000000000001';
SQL
}

case "$action" in
  create)
    remove
    psql <<'SQL'
INSERT INTO patient (id, name, cpf, birth_date, phone, email, created_at, last_updated_at, created_by, last_updated_by)
VALUES ('f0000000-0000-4000-8000-000000000001', 'Paciente do cenário inconsistente', '11144477735', '1990-01-01',
        NULL, NULL, now(), now(), 'postman-collection', 'postman-collection');
INSERT INTO user_account (id, login, password_hash, patient_id, doctor_id, nurse_id, created_at, last_updated_at, created_by, last_updated_by)
SELECT 'f0000000-0000-4000-8000-000000000002', 'medico.inconsistente', password_hash,
       'f0000000-0000-4000-8000-000000000001', NULL, NULL, now(), now(), 'postman-collection', 'postman-collection'
FROM user_account WHERE login = 'dr.house';
INSERT INTO user_role (user_id, role_id)
SELECT 'f0000000-0000-4000-8000-000000000002', id FROM role WHERE name = 'ROLE_DOCTOR';
SQL
    echo "medico.inconsistente criado (DOCTOR vinculado a um paciente)." ;;
  remove)
    remove
    echo "medico.inconsistente removido." ;;
  *)
    echo "Uso: $0 create|remove" >&2
    exit 2 ;;
esac
