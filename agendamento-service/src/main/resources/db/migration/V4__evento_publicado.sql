CREATE TABLE evento_publicado (
    id uuid PRIMARY KEY,
    tipo varchar(24) NOT NULL CHECK (tipo IN
        ('CONSULTA_AGENDADA','CONSULTA_REAGENDADA','CONSULTA_CANCELADA','CONSULTA_REALIZADA')),
    consulta_id uuid NOT NULL REFERENCES consulta ON DELETE CASCADE,
    versao integer NOT NULL,
    payload jsonb NOT NULL,
    ocorrido_em timestamptz NOT NULL,
    publicado_em timestamptz,
    tentativas integer NOT NULL DEFAULT 0,
    status varchar(12) NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE','PUBLICADO')),
    UNIQUE (consulta_id, versao)
);
CREATE INDEX ix_evento_publicado_varredura ON evento_publicado (status, tentativas, ocorrido_em);
