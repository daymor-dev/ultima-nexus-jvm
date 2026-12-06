-- The shared audit-trail table every @History entity records into.
-- Idempotent: an application that provisions the table through its own migration keeps that definition.
CREATE TABLE IF NOT EXISTS entity_history (
    id UUID NOT NULL,
    entity_type VARCHAR(200) NOT NULL,
    entity_id VARCHAR(200) NOT NULL,
    revision BIGINT NOT NULL,
    kind VARCHAR(20) NOT NULL,
    changed_by VARCHAR(200),
    changed_at TIMESTAMP NOT NULL,
    tenant VARCHAR(200),
    state_json TEXT NOT NULL,
    CONSTRAINT pk_entity_history PRIMARY KEY (id),
    CONSTRAINT uk_entity_history_revision UNIQUE (entity_type, entity_id, revision)
);

-- Serves the natural read: one entity's trail, newest revision first.
CREATE INDEX IF NOT EXISTS ix_entity_history_trail ON entity_history (entity_type, entity_id, revision DESC);
