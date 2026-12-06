-- The per-subject encryption keys a crypto-shred destroys.
-- Idempotent: an application that provisions the table through its own migration keeps that definition.
CREATE TABLE IF NOT EXISTS subject_key (
    subject_type VARCHAR(200) NOT NULL,
    subject_id VARCHAR(200) NOT NULL,
    tenant VARCHAR(200) NOT NULL DEFAULT '',
    key_material BYTEA NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_subject_key PRIMARY KEY (subject_type, subject_id, tenant)
);
