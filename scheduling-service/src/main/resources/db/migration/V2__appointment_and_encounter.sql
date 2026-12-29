CREATE TABLE appointment (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    patient_id uuid NOT NULL REFERENCES patient,
    doctor_id uuid NOT NULL REFERENCES doctor,
    scheduled_at timestamptz NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED','CANCELLED','COMPLETED')),
    reason varchar(500),
    version integer NOT NULL DEFAULT 1 CHECK (version > 0),
    registered_by_user_id uuid NOT NULL REFERENCES user_account,
    cancelled_by_user_id uuid REFERENCES user_account,
    cancelled_at timestamptz,
    cancellation_reason varchar(500),
    created_at timestamptz NOT NULL DEFAULT now(),
    last_updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((status = 'CANCELLED' AND cancelled_at IS NOT NULL AND cancelled_by_user_id IS NOT NULL)
        OR (status <> 'CANCELLED' AND cancelled_at IS NULL AND cancelled_by_user_id IS NULL AND cancellation_reason IS NULL))
);

CREATE UNIQUE INDEX uk_appointment_schedule_doctor ON appointment (doctor_id, scheduled_at)
    WHERE status <> 'CANCELLED';
CREATE INDEX ix_appointment_schedule_doctor ON appointment (doctor_id, scheduled_at);
CREATE INDEX ix_appointment_patient ON appointment (patient_id, scheduled_at);
CREATE INDEX ix_appointment_status ON appointment (status);
CREATE INDEX ix_appointment_registered_by ON appointment (registered_by_user_id);

CREATE TABLE encounter (
    appointment_id uuid PRIMARY KEY REFERENCES appointment,
    doctor_id uuid NOT NULL REFERENCES doctor,
    notes text NOT NULL CHECK (length(trim(notes)) BETWEEN 1 AND 4000),
    recorded_at timestamptz NOT NULL
);
