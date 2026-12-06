-- Team memos: every memo belongs to the tenant it was written in. Hand-written because the generated R2DBC stack
-- does not confine rows to a tenant; the memo SQL names the tenant in every statement instead.
CREATE TABLE memo (id uuid NOT NULL, tenant varchar NOT NULL, text varchar NOT NULL, PRIMARY KEY (id));
CREATE INDEX memo_tenant_id_idx ON memo (tenant, id);
