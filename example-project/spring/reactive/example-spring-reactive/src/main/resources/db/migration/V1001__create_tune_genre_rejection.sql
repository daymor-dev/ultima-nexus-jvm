-- The tunes the genre enrichment could not fill (TuneGenreSource.rejected), so its sweep leaves them alone. It is not
-- an entity, so no migration is generated for it: the application owns this schema. Versioned after every generated
-- script so a regenerated migration set never renumbers past it.
CREATE TABLE tune_genre_rejection (
    tune_id UUID PRIMARY KEY REFERENCES tune (id) ON DELETE CASCADE,
    reason VARCHAR(16) NOT NULL,
    rejected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
