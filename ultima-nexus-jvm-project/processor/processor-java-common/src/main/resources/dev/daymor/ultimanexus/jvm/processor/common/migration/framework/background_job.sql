-- The durable background-job queue.
-- Idempotent: an application that provisions this table through its own migration keeps that definition.
CREATE TABLE IF NOT EXISTS background_job (
    id VARCHAR(64) NOT NULL,
    seq BIGINT GENERATED ALWAYS AS IDENTITY,
    kind VARCHAR(200) NOT NULL,
    job_key VARCHAR(200) NOT NULL,
    dedupe_key VARCHAR(200),
    key_policy VARCHAR(20) NOT NULL,
    payload TEXT NOT NULL,
    state VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    due_at TIMESTAMP NOT NULL,
    claim_token VARCHAR(64),
    last_error VARCHAR(2000),
    enqueued_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_background_job PRIMARY KEY (id),
    CONSTRAINT uq_background_job_dedupe UNIQUE (kind, dedupe_key)
);

-- Claiming and recovery read one kind's rows by state and due time on every poll.
CREATE INDEX IF NOT EXISTS ix_background_job_due ON background_job (kind, state, due_at);

-- Per-key ordering, supersession and the status listing read one key's jobs in enqueue order.
CREATE INDEX IF NOT EXISTS ix_background_job_key ON background_job (kind, job_key, seq);

-- Retention deletes finished jobs by when they finished.
CREATE INDEX IF NOT EXISTS ix_background_job_finished ON background_job (state, updated_at);
