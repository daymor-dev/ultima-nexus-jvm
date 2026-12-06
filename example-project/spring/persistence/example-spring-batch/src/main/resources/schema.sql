-- The legacy table the Consignment @BatchLoad job reads from. It is not a mapped entity, so the
-- schema initializer, not Hibernate, owns it; dropping it first keeps every start seeded identically.
DROP TABLE IF EXISTS legacy_consignment;

CREATE TABLE legacy_consignment (
    legacy_id BIGINT      NOT NULL PRIMARY KEY,
    reference VARCHAR(64) NOT NULL,
    carrier   VARCHAR(64) NOT NULL
);
