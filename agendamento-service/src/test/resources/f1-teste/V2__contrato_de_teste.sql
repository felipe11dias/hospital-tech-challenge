-- Contrato mínimo das tabelas lidas por F2/F3. Esta localização só existe no classpath de teste.
create table paciente (id uuid primary key, nome text, email text, cpf text, data_nascimento date,
    created_at timestamptz, last_updated_at timestamptz, created_by text, last_updated_by text);
create table medico (id uuid primary key, nome text, crm text, especialidade text,
    created_at timestamptz, last_updated_at timestamptz, created_by text, last_updated_by text);
create table enfermeiro (id uuid primary key, nome text, coren text,
    created_at timestamptz, last_updated_at timestamptz, created_by text, last_updated_by text);
create table usuario (id uuid primary key, login text unique, senha_hash text, medico_id uuid, enfermeiro_id uuid,
    paciente_id uuid, created_at timestamptz, last_updated_at timestamptz, created_by text, last_updated_by text);
create table perfil (id uuid primary key, nome text unique, descricao text,
    created_at timestamptz, last_updated_at timestamptz, created_by text, last_updated_by text);
create table usuario_perfil (usuario_id uuid primary key, perfil_id uuid);
