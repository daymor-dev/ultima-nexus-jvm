-- The managed-webhook subscription registry and its delivery record.
-- Idempotent: an application that provisions these tables through its own migration keeps that definition.
CREATE TABLE IF NOT EXISTS webhook_subscription (
    id VARCHAR(64) NOT NULL,
    endpoint VARCHAR(2000) NOT NULL,
    event_types VARCHAR(2000) NOT NULL DEFAULT '',
    tenant VARCHAR(200) NOT NULL DEFAULT '',
    secret VARCHAR(200) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_webhook_subscription PRIMARY KEY (id)
);

-- Matching an event to its subscribers reads by tenant on every publish, so it is the one index that matters.
CREATE INDEX IF NOT EXISTS ix_webhook_subscription_tenant ON webhook_subscription (tenant, active);

CREATE TABLE IF NOT EXISTS webhook_delivery (
    id VARCHAR(64) NOT NULL,
    subscription_id VARCHAR(64) NOT NULL,
    event_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(200) NOT NULL,
    entity_type VARCHAR(200) NOT NULL,
    entity_id VARCHAR(200) NOT NULL,
    payload TEXT NOT NULL,
    tenant VARCHAR(200) NOT NULL DEFAULT '',
    occurred_at TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP,
    last_status_code INTEGER,
    last_error VARCHAR(2000),
    updated_at TIMESTAMP NOT NULL,
    claim_token VARCHAR(64),
    claimed_until TIMESTAMP,
    CONSTRAINT pk_webhook_delivery PRIMARY KEY (id)
);

-- The delivery loop claims by "due now", so the schedule columns carry the hot read. A claim stamps
-- claim_token and claimed_until on the row, so two drainers never attempt one delivery at once.
CREATE INDEX IF NOT EXISTS ix_webhook_delivery_due ON webhook_delivery (status, next_attempt_at);

-- The failure view lists one subscription's deliveries newest first.
CREATE INDEX IF NOT EXISTS ix_webhook_delivery_subscription ON webhook_delivery (subscription_id, updated_at);
