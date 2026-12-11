CREATE TABLE consulta (
    id uuid PRIMARY KEY,
    paciente_id uuid NOT NULL REFERENCES paciente,
    medico_id uuid NOT NULL REFERENCES medico,
    data_hora timestamptz NOT NULL,
    status varchar(16) NOT NULL CHECK (status IN ('AGENDADA', 'CANCELADA', 'REALIZADA')),
    motivo varchar(500),
    versao integer NOT NULL DEFAULT 1 CHECK (versao >= 1),
    registrado_por_usuario_id uuid NOT NULL REFERENCES usuario,
    cancelado_por_usuario_id uuid REFERENCES usuario,
    cancelado_em timestamptz,
    motivo_cancelamento varchar(500),
    created_at timestamptz NOT NULL,
    last_updated_at timestamptz NOT NULL
);

CREATE UNIQUE INDEX uk_consulta_agenda_medico ON consulta (medico_id, data_hora)
    WHERE status <> 'CANCELADA';
CREATE INDEX ix_consulta_paciente ON consulta (paciente_id, data_hora);
CREATE INDEX ix_consulta_status ON consulta (status);
CREATE INDEX ix_consulta_registrado_por ON consulta (registrado_por_usuario_id);

CREATE TABLE atendimento (
    consulta_id uuid PRIMARY KEY REFERENCES consulta ON DELETE CASCADE,
    medico_id uuid NOT NULL REFERENCES medico,
    observacoes text NOT NULL CHECK (length(trim(observacoes)) > 0),
    registrado_em timestamptz NOT NULL
);
