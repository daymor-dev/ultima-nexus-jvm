-- Added after create_account shipped (the purge of ended sign-ins is keyed on this column), so it is a script of its
-- own: a database that already holds create_account takes this one next.
CREATE INDEX IF NOT EXISTS ix_account_sign_in_authenticated ON account_sign_in (authenticated_at);
