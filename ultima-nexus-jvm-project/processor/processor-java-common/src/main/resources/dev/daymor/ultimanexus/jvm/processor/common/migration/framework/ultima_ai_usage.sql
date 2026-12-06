CREATE TABLE IF NOT EXISTS ultima_ai_usage (
    model          varchar(200) NOT NULL,
    usage_day      date         NOT NULL,
    requests       integer      NOT NULL DEFAULT 0,
    embed_requests integer      NOT NULL DEFAULT 0,
    tokens_est     bigint       NOT NULL DEFAULT 0,
    blocked_until  timestamptz,
    updated_at     timestamptz  NOT NULL,
    PRIMARY KEY (model, usage_day)
);
