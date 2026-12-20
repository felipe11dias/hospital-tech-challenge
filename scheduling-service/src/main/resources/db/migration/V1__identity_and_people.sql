-- ============================================================================
-- scheduling · V1 — identidade e cadastros (F1, Sprint 1)
--
-- Modelo v1 de docs/db/v1-identidade-e-cadastros.dbml, sem redesenho (ADR-013), com os nomes em
-- ingles (ADR-018), e a carga de demonstracao de specs/001-autenticacao/data-model.md. Migracao
-- aplicada nunca e editada: o schema evolui por uma versao nova.
-- ============================================================================

-- ---------------------------------------------------------------- perfis

CREATE TABLE role (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(30)  NOT NULL,
    description     varchar(120) NOT NULL,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_role_name UNIQUE (name),
    -- Dominio fechado por CHECK, nunca CREATE TYPE (docs/db, convencoes). O name guarda a
    -- authority com prefixo; o claim roles do JWT vai sem ele (ADR-007).
    CONSTRAINT ck_role_name CHECK (name IN ('ROLE_DOCTOR', 'ROLE_NURSE', 'ROLE_PATIENT'))
);

-- ---------------------------------------------------------------- cadastros de pessoa

CREATE TABLE patient (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(120) NOT NULL,
    cpf             varchar(11)  NOT NULL,
    birth_date      date         NOT NULL,
    phone           varchar(20),
    email           varchar(255),  -- anulavel: a F4 FR-013 trata o paciente sem e-mail
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_patient_cpf UNIQUE (cpf)
);

CREATE TABLE doctor (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(120) NOT NULL,
    crm             varchar(20)  NOT NULL,
    specialty       varchar(80)  NOT NULL,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_doctor_crm UNIQUE (crm)
);

CREATE TABLE nurse (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    name            varchar(120) NOT NULL,
    coren           varchar(20)  NOT NULL,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_nurse_coren UNIQUE (coren)
);

-- ---------------------------------------------------------------- usuarios
-- user_account, e nao user: user e palavra reservada no PostgreSQL.

CREATE TABLE user_account (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    login           varchar(60)  NOT NULL,
    password_hash   varchar(255) NOT NULL,  -- somente BCrypt (F1 FR-002)
    patient_id      uuid,
    doctor_id       uuid,
    nurse_id        uuid,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_user_account_login   UNIQUE (login),
    -- Dois logins nao apontam para o mesmo cadastro (F1 FR-013).
    CONSTRAINT uk_user_account_patient UNIQUE (patient_id),
    CONSTRAINT uk_user_account_doctor  UNIQUE (doctor_id),
    CONSTRAINT uk_user_account_nurse   UNIQUE (nurse_id),
    -- Exatamente um cadastro de pessoa por usuario (F1 FR-013).
    CONSTRAINT ck_user_account_one_person CHECK (num_nonnulls(patient_id, doctor_id, nurse_id) = 1),
    CONSTRAINT fk_user_account_patient FOREIGN KEY (patient_id) REFERENCES patient (id) ON DELETE RESTRICT,
    CONSTRAINT fk_user_account_doctor  FOREIGN KEY (doctor_id)  REFERENCES doctor (id)  ON DELETE RESTRICT,
    CONSTRAINT fk_user_account_nurse   FOREIGN KEY (nurse_id)   REFERENCES nurse (id)   ON DELETE RESTRICT
);

CREATE TABLE user_role (
    user_id uuid NOT NULL,
    role_id uuid NOT NULL,
    CONSTRAINT pk_user_role PRIMARY KEY (user_id, role_id),
    -- Perfil unico por usuario (F1 FR-001, CA14): liberar acumulo de papeis e apagar este indice (ADR-013).
    CONSTRAINT uk_user_role_user UNIQUE (user_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES user_account (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES role (id)         ON DELETE RESTRICT
);

CREATE INDEX ix_user_role_role ON user_role (role_id);

-- ---------------------------------------------------------------- carga de demonstracao
-- Identificadores fixos para a collection e os testes (data-model.md). As senhas so existem no
-- README; aqui fica apenas o hash BCrypt de custo 10 (constituicao, Principio III).

INSERT INTO role (name, description, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('ROLE_DOCTOR',  'Medico: agenda, edita consultas e registra o atendimento', now(), now(), 'initial-load', 'initial-load'),
    ('ROLE_NURSE',   'Enfermeiro: registra e edita consultas',                   now(), now(), 'initial-load', 'initial-load'),
    ('ROLE_PATIENT', 'Paciente: ve apenas as proprias consultas',                now(), now(), 'initial-load', 'initial-load');

INSERT INTO patient (id, name, cpf, birth_date, phone, email, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('a1000000-0000-4000-8000-000000000001', 'Maria Souza', '52998224725', DATE '1985-04-12', '11987654321', 'maria@exemplo.com',
     now(), now(), 'initial-load', 'initial-load');

INSERT INTO doctor (id, name, crm, specialty, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('b1000000-0000-4000-8000-000000000001', 'Gregory House', 'CRM-SP 123456', 'Clínica médica',
     now(), now(), 'initial-load', 'initial-load');

INSERT INTO nurse (id, name, coren, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('c1000000-0000-4000-8000-000000000001', 'Ana Lima', 'COREN-SP 654321',
     now(), now(), 'initial-load', 'initial-load');

INSERT INTO user_account (id, login, password_hash, patient_id, doctor_id, nurse_id, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('d1000000-0000-4000-8000-000000000001', 'dr.house',
     '$2a$10$1nEvL1iugaId69Vyp0TAdeHmreMz5oQhiZC8lIJjvMo6CUVliMVQ.',
     NULL, 'b1000000-0000-4000-8000-000000000001', NULL, now(), now(), 'initial-load', 'initial-load'),
    ('d1000000-0000-4000-8000-000000000002', 'enf.ana',
     '$2a$10$jC9EODRPyssFrpxGep8Dw.ypRTKXAcEKor4ZX68CIBJ9bwS4plk4K',
     NULL, NULL, 'c1000000-0000-4000-8000-000000000001', now(), now(), 'initial-load', 'initial-load'),
    ('d1000000-0000-4000-8000-000000000003', 'paciente.maria',
     '$2a$10$mrr3AzsfuCGIzeBEbQAs6.R7nPSUV2bfQ3Q5gN3PfPDkxutQqpTe.',
     'a1000000-0000-4000-8000-000000000001', NULL, NULL, now(), now(), 'initial-load', 'initial-load');

INSERT INTO user_role (user_id, role_id)
SELECT u.id, r.id
  FROM user_account u
  JOIN role r ON r.name = CASE u.login
                            WHEN 'dr.house'       THEN 'ROLE_DOCTOR'
                            WHEN 'enf.ana'        THEN 'ROLE_NURSE'
                            WHEN 'paciente.maria' THEN 'ROLE_PATIENT'
                          END;
