-- Added after create_background_job shipped (each job runs under the tenant it was enqueued under, and one tenant's
-- keys, dedupe keys, ordering and replacement never reach another's), so it is a script of its own: a database that
-- already holds create_background_job takes this one next. The empty string is a job enqueued with no tenant.
ALTER TABLE background_job ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(200) NOT NULL DEFAULT '';

-- A dedupe key is one tenant's own: the same key from two tenants records two jobs.
ALTER TABLE background_job DROP CONSTRAINT IF EXISTS uq_background_job_dedupe;
CREATE UNIQUE INDEX IF NOT EXISTS uq_background_job_tenant_dedupe ON background_job (tenant_id, kind, dedupe_key);
