insert into paciente (id, nome, email, cpf, data_nascimento, created_at, last_updated_at, created_by, last_updated_by) values
    ('00000000-0000-4000-8000-000000000001', 'Paciente de teste', 'sprint2@example.invalid', '00000000001', '1990-01-01', now(), now(), 'teste', 'teste')
on conflict do nothing;
insert into medico (id, nome, crm, especialidade, created_at, last_updated_at, created_by, last_updated_by) values
    ('00000000-0000-4000-8000-000000000002', 'Médico da agenda', 'S2-01', 'Clínica', now(), now(), 'teste', 'teste'),
    ('00000000-0000-4000-8000-000000000003', 'Outro médico', 'S2-02', 'Cardiologia', now(), now(), 'teste', 'teste')
on conflict do nothing;
insert into enfermeiro (id, nome, coren, created_at, last_updated_at, created_by, last_updated_by) values
    ('00000000-0000-4000-8000-000000000004', 'Enfermeira da recepção', 'S2-01', now(), now(), 'teste', 'teste')
on conflict do nothing;
insert into perfil (id, nome, descricao, created_at, last_updated_at, created_by, last_updated_by) values
    ('00000000-0000-4000-8000-000000000005', 'ROLE_MEDICO', 'Médico', now(), now(), 'teste', 'teste'),
    ('00000000-0000-4000-8000-000000000006', 'ROLE_ENFERMEIRO', 'Enfermeiro', now(), now(), 'teste', 'teste')
on conflict do nothing;
insert into usuario (id, login, senha_hash, medico_id, created_at, last_updated_at, created_by, last_updated_by) values
    ('00000000-0000-4000-8000-000000000007', 'sprint2.MEDICO', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '00000000-0000-4000-8000-000000000003', now(), now(), 'teste', 'teste')
on conflict do nothing;
insert into usuario_perfil (usuario_id, perfil_id) select '00000000-0000-4000-8000-000000000007', id from perfil where nome = 'ROLE_MEDICO' on conflict do nothing;
insert into usuario (id, login, senha_hash, enfermeiro_id, created_at, last_updated_at, created_by, last_updated_by) values
    ('00000000-0000-4000-8000-000000000008', 'sprint2.ENFERMEIRO', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', '00000000-0000-4000-8000-000000000004', now(), now(), 'teste', 'teste')
on conflict do nothing;
insert into usuario_perfil (usuario_id, perfil_id) select '00000000-0000-4000-8000-000000000008', id from perfil where nome = 'ROLE_ENFERMEIRO' on conflict do nothing;
