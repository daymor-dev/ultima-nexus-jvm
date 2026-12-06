CREATE EXTENSION IF NOT EXISTS vector;
CREATE TABLE IF NOT EXISTS ${table} (id text NOT NULL, model text NOT NULL, content text NOT NULL, metadata jsonb NOT NULL DEFAULT '{}'::jsonb, embedding vector(${dimension}) NOT NULL, PRIMARY KEY (model, id));
CREATE INDEX IF NOT EXISTS ${table}_embedding_idx ON ${table} USING ${method} (embedding ${operatorClass});
