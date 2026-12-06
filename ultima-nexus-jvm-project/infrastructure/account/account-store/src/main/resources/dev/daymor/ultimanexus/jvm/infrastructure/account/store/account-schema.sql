-- The local account module: accounts, sign-in bookkeeping, refresh-token families, one-time tokens and federated links.
-- Idempotent: an application that provisions these tables through its own migration keeps that definition.
CREATE TABLE IF NOT EXISTS local_account (
    id UUID NOT NULL,
    username VARCHAR(64) NOT NULL,
    email VARCHAR(254),
    status VARCHAR(16) NOT NULL,
    password_hash VARCHAR(200),
    email_verified_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_local_account PRIMARY KEY (id)
);

-- A name or an address belongs to one account whatever its letter case; the sign-in lookups read by the lowered text.
CREATE UNIQUE INDEX IF NOT EXISTS ux_local_account_username ON local_account (lower(username));

CREATE UNIQUE INDEX IF NOT EXISTS ux_local_account_email ON local_account (lower(email)) WHERE email IS NOT NULL;

CREATE TABLE IF NOT EXISTS local_account_role (
    account_id UUID NOT NULL,
    role VARCHAR(100) NOT NULL,
    CONSTRAINT pk_local_account_role PRIMARY KEY (account_id, role),
    CONSTRAINT fk_local_account_role_account FOREIGN KEY (account_id) REFERENCES local_account (id) ON DELETE CASCADE
);

-- The failure counter, the lock and the session generation (the ver claim) of one account.
CREATE TABLE IF NOT EXISTS account_sign_in_state (
    account_id UUID NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMP WITH TIME ZONE,
    token_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_account_sign_in_state PRIMARY KEY (account_id)
);

-- One row per sign-in; its id is the family of the refresh tokens it issued, its time is the auth_time claim.
CREATE TABLE IF NOT EXISTS account_sign_in (
    id UUID NOT NULL,
    account_id UUID NOT NULL,
    authenticated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_account_sign_in PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS ix_account_sign_in_account ON account_sign_in (account_id);

-- Refresh tokens are stored as the SHA-256 of the secret. family_expires_at is the absolute lifetime of the family:
-- a rotation never extends a token past it.
CREATE TABLE IF NOT EXISTS account_refresh_token (
    id UUID NOT NULL,
    account_id UUID NOT NULL,
    family_id UUID NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    family_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    rotated_at TIMESTAMP WITH TIME ZONE,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_account_refresh_token PRIMARY KEY (id),
    CONSTRAINT uq_account_refresh_token_hash UNIQUE (token_hash)
);

CREATE INDEX IF NOT EXISTS ix_account_refresh_token_account ON account_refresh_token (account_id);

CREATE INDEX IF NOT EXISTS ix_account_refresh_token_family ON account_refresh_token (family_id);

CREATE INDEX IF NOT EXISTS ix_account_refresh_token_expires ON account_refresh_token (expires_at);

-- Single-use codes for verification, reset and change flows, stored as the SHA-256 of the secret.
CREATE TABLE IF NOT EXISTS account_one_time_token (
    id UUID NOT NULL,
    account_id UUID NOT NULL,
    purpose VARCHAR(64) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    email VARCHAR(254),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_account_one_time_token PRIMARY KEY (id),
    CONSTRAINT uq_account_one_time_token_hash UNIQUE (token_hash)
);

CREATE INDEX IF NOT EXISTS ix_account_one_time_token_account ON account_one_time_token (account_id, purpose);

CREATE INDEX IF NOT EXISTS ix_account_one_time_token_expires ON account_one_time_token (expires_at);

CREATE TABLE IF NOT EXISTS account_federated_link (
    id UUID NOT NULL,
    account_id UUID NOT NULL,
    provider VARCHAR(64) NOT NULL,
    federated_key VARCHAR(320) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_account_federated_link PRIMARY KEY (id),
    CONSTRAINT uq_account_federated_link_key UNIQUE (federated_key)
);

CREATE INDEX IF NOT EXISTS ix_account_federated_link_account ON account_federated_link (account_id);

-- Durable hand-off codes of the federated broker, for a cluster that cannot keep them in memory.
CREATE TABLE IF NOT EXISTS account_federated_code (
    id UUID NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    intent VARCHAR(32) NOT NULL,
    client_id VARCHAR(64) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    email VARCHAR(254),
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    display_name VARCHAR(200),
    code_challenge VARCHAR(43) NOT NULL,
    redirect_uri VARCHAR(512) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_account_federated_code PRIMARY KEY (id),
    CONSTRAINT uq_account_federated_code_hash UNIQUE (code_hash)
);

CREATE INDEX IF NOT EXISTS ix_account_federated_code_expires ON account_federated_code (expires_at);

-- Added after create_account shipped (the purge of ended sign-ins is keyed on this column), so it is a script of its
-- own: a database that already holds create_account takes this one next.
CREATE INDEX IF NOT EXISTS ix_account_sign_in_authenticated ON account_sign_in (authenticated_at);
