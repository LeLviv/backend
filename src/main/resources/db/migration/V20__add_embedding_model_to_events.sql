ALTER TABLE events
    ADD COLUMN embedding_model VARCHAR(100);

CREATE INDEX idx_events_embedding_model
    ON events (embedding_model)
    WHERE embedding IS NOT NULL;
