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

-- Added after create_background_job shipped (each job runs under the tenant it was enqueued under, and one tenant's
-- keys, dedupe keys, ordering and replacement never reach another's), so it is a script of its own: a database that
-- already holds create_background_job takes this one next. The empty string is a job enqueued with no tenant.
ALTER TABLE background_job ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(200) NOT NULL DEFAULT '';

-- A dedupe key is one tenant's own: the same key from two tenants records two jobs.
ALTER TABLE background_job DROP CONSTRAINT IF EXISTS uq_background_job_dedupe;
CREATE UNIQUE INDEX IF NOT EXISTS uq_background_job_tenant_dedupe ON background_job (tenant_id, kind, dedupe_key);
