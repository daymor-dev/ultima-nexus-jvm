-- The table the waybill approval handler writes. It is not an entity, so no migration is generated for it: the
-- application owns this schema. Versioned after every generated script so a regenerated migration set never
-- renumbers past it. The framework's own tables (transition_history, feature_flag_override) are in the generated
-- chain, selected by the frameworkTables compiler option in build.gradle.kts.
CREATE TABLE waybill_approval (
    waybill_id UUID PRIMARY KEY,
    approved_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
