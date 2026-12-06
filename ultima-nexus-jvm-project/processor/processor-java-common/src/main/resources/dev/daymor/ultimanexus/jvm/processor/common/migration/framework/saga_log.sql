-- The shared saga log every orchestrated saga records its progress into.
-- Idempotent: an application that provisions the tables through its own migration keeps that definition.
CREATE TABLE IF NOT EXISTS saga_log (
    saga_id VARCHAR(200) NOT NULL,
    saga_name VARCHAR(200) NOT NULL,
    status VARCHAR(30) NOT NULL,
    started_at TIMESTAMP NOT NULL,
    ended_at TIMESTAMP,
    CONSTRAINT pk_saga_log PRIMARY KEY (saga_id)
);

-- Serves the recovery read: every saga that has not reached a terminal status.
CREATE INDEX IF NOT EXISTS ix_saga_log_status ON saga_log (status, started_at DESC);

CREATE TABLE IF NOT EXISTS saga_log_step (
    saga_id VARCHAR(200) NOT NULL,
    step_position INT NOT NULL,
    step_name VARCHAR(200) NOT NULL,
    step_kind VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    failure TEXT,
    CONSTRAINT pk_saga_log_step PRIMARY KEY (saga_id, step_position),
    CONSTRAINT fk_saga_log_step_saga FOREIGN KEY (saga_id) REFERENCES saga_log (saga_id) ON DELETE CASCADE
);
