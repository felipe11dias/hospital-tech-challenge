-- ============================================================================
-- agendamento · V1 — identidade e cadastros (F1, Sprint 1)
--
-- Modelo v1 de docs/db/v1-identidade-e-cadastros.dbml, sem redesenho (ADR-013), e a carga de
-- demonstracao de specs/001-autenticacao/data-model.md. Migracao aplicada nunca e editada: o
-- schema evolui por uma versao nova.
-- ============================================================================

-- ---------------------------------------------------------------- perfis

CREATE TABLE perfil (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    nome            varchar(30)  NOT NULL,
    descricao       varchar(120) NOT NULL,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_perfil_nome UNIQUE (nome),
    -- Dominio fechado por CHECK, nunca CREATE TYPE (docs/db, convencoes). O nome guarda a
    -- authority com prefixo; o claim roles do JWT vai sem ele (ADR-007).
    CONSTRAINT ck_perfil_nome CHECK (nome IN ('ROLE_MEDICO', 'ROLE_ENFERMEIRO', 'ROLE_PACIENTE'))
);

-- ---------------------------------------------------------------- cadastros de pessoa

CREATE TABLE paciente (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    nome            varchar(120) NOT NULL,
    cpf             varchar(11)  NOT NULL,
    data_nascimento date         NOT NULL,
    telefone        varchar(20),
    email           varchar(255),  -- anulavel: a F4 FR-013 trata o paciente sem e-mail
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_paciente_cpf UNIQUE (cpf)
);

CREATE TABLE medico (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    nome            varchar(120) NOT NULL,
    crm             varchar(20)  NOT NULL,
    especialidade   varchar(80)  NOT NULL,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_medico_crm UNIQUE (crm)
);

CREATE TABLE enfermeiro (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    nome            varchar(120) NOT NULL,
    coren           varchar(20)  NOT NULL,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_enfermeiro_coren UNIQUE (coren)
);

-- ---------------------------------------------------------------- usuarios

CREATE TABLE usuario (
    id              uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    login           varchar(60)  NOT NULL,
    senha_hash      varchar(255) NOT NULL,  -- somente BCrypt (F1 FR-002)
    paciente_id     uuid,
    medico_id       uuid,
    enfermeiro_id   uuid,
    created_at      timestamptz  NOT NULL,
    last_updated_at timestamptz  NOT NULL,
    created_by      varchar(60)  NOT NULL,
    last_updated_by varchar(60)  NOT NULL,
    CONSTRAINT uk_usuario_login      UNIQUE (login),
    -- Dois logins nao apontam para o mesmo cadastro (F1 FR-013).
    CONSTRAINT uk_usuario_paciente   UNIQUE (paciente_id),
    CONSTRAINT uk_usuario_medico     UNIQUE (medico_id),
    CONSTRAINT uk_usuario_enfermeiro UNIQUE (enfermeiro_id),
    -- Exatamente um cadastro de pessoa por usuario (F1 FR-013).
    CONSTRAINT ck_usuario_uma_pessoa CHECK (num_nonnulls(paciente_id, medico_id, enfermeiro_id) = 1),
    CONSTRAINT fk_usuario_paciente   FOREIGN KEY (paciente_id)   REFERENCES paciente (id)   ON DELETE RESTRICT,
    CONSTRAINT fk_usuario_medico     FOREIGN KEY (medico_id)     REFERENCES medico (id)     ON DELETE RESTRICT,
    CONSTRAINT fk_usuario_enfermeiro FOREIGN KEY (enfermeiro_id) REFERENCES enfermeiro (id) ON DELETE RESTRICT
);

CREATE TABLE usuario_perfil (
    usuario_id uuid NOT NULL,
    perfil_id  uuid NOT NULL,
    CONSTRAINT pk_usuario_perfil PRIMARY KEY (usuario_id, perfil_id),
    -- Perfil unico por usuario (F1 FR-001, CA14): liberar acumulo de papeis e apagar este indice (ADR-013).
    CONSTRAINT uk_usuario_perfil_usuario UNIQUE (usuario_id),
    CONSTRAINT fk_usuario_perfil_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE,
    CONSTRAINT fk_usuario_perfil_perfil  FOREIGN KEY (perfil_id)  REFERENCES perfil (id)  ON DELETE RESTRICT
);

CREATE INDEX ix_usuario_perfil_perfil ON usuario_perfil (perfil_id);

-- ---------------------------------------------------------------- carga de demonstracao
-- Identificadores fixos para a collection e os testes (data-model.md). As senhas so existem no
-- README; aqui fica apenas o hash BCrypt de custo 10 (constituicao, Principio III).

INSERT INTO perfil (nome, descricao, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('ROLE_MEDICO',     'Medico: agenda, edita consultas e registra o atendimento', now(), now(), 'carga-inicial', 'carga-inicial'),
    ('ROLE_ENFERMEIRO', 'Enfermeiro: registra e edita consultas',                   now(), now(), 'carga-inicial', 'carga-inicial'),
    ('ROLE_PACIENTE',   'Paciente: ve apenas as proprias consultas',                now(), now(), 'carga-inicial', 'carga-inicial');

INSERT INTO paciente (id, nome, cpf, data_nascimento, telefone, email, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('a1000000-0000-4000-8000-000000000001', 'Maria Souza', '52998224725', DATE '1985-04-12', '11987654321', 'maria@exemplo.com',
     now(), now(), 'carga-inicial', 'carga-inicial');

INSERT INTO medico (id, nome, crm, especialidade, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('b1000000-0000-4000-8000-000000000001', 'Gregory House', 'CRM-SP 123456', 'Clínica médica',
     now(), now(), 'carga-inicial', 'carga-inicial');

INSERT INTO enfermeiro (id, nome, coren, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('c1000000-0000-4000-8000-000000000001', 'Ana Lima', 'COREN-SP 654321',
     now(), now(), 'carga-inicial', 'carga-inicial');

INSERT INTO usuario (id, login, senha_hash, paciente_id, medico_id, enfermeiro_id, created_at, last_updated_at, created_by, last_updated_by) VALUES
    ('d1000000-0000-4000-8000-000000000001', 'dr.house',
     '$2a$10$1nEvL1iugaId69Vyp0TAdeHmreMz5oQhiZC8lIJjvMo6CUVliMVQ.',
     NULL, 'b1000000-0000-4000-8000-000000000001', NULL, now(), now(), 'carga-inicial', 'carga-inicial'),
    ('d1000000-0000-4000-8000-000000000002', 'enf.ana',
     '$2a$10$jC9EODRPyssFrpxGep8Dw.ypRTKXAcEKor4ZX68CIBJ9bwS4plk4K',
     NULL, NULL, 'c1000000-0000-4000-8000-000000000001', now(), now(), 'carga-inicial', 'carga-inicial'),
    ('d1000000-0000-4000-8000-000000000003', 'paciente.maria',
     '$2a$10$mrr3AzsfuCGIzeBEbQAs6.R7nPSUV2bfQ3Q5gN3PfPDkxutQqpTe.',
     'a1000000-0000-4000-8000-000000000001', NULL, NULL, now(), now(), 'carga-inicial', 'carga-inicial');

INSERT INTO usuario_perfil (usuario_id, perfil_id)
SELECT u.id, p.id
  FROM usuario u
  JOIN perfil p ON p.nome = CASE u.login
                              WHEN 'dr.house'       THEN 'ROLE_MEDICO'
                              WHEN 'enf.ana'        THEN 'ROLE_ENFERMEIRO'
                              WHEN 'paciente.maria' THEN 'ROLE_PACIENTE'
                            END;
