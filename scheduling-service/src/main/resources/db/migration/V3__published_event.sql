CREATE TABLE published_event (
    id uuid PRIMARY KEY,
    type varchar(40) NOT NULL CHECK (type IN ('APPOINTMENT_SCHEDULED','APPOINTMENT_RESCHEDULED',
                                            'APPOINTMENT_CANCELLED','APPOINTMENT_COMPLETED')),
    appointment_id uuid NOT NULL REFERENCES appointment,
    version integer NOT NULL CHECK (version > 0),
    payload jsonb NOT NULL,
    occurred_at timestamptz NOT NULL,
    UNIQUE (appointment_id, version)
);
CREATE INDEX ix_published_event_appointment ON published_event (appointment_id, occurred_at);

CREATE TABLE event_delivery (
    event_id uuid NOT NULL REFERENCES published_event,
    channel varchar(10) NOT NULL CHECK (channel IN ('KAFKA','RABBITMQ')),
    status varchar(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','PUBLISHED')),
    attempts integer NOT NULL DEFAULT 0,
    last_error varchar(500),
    delivered_at timestamptz,
    PRIMARY KEY (event_id, channel)
);
CREATE INDEX ix_event_delivery_sweep ON event_delivery (channel, status);
