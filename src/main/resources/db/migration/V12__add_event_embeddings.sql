CREATE EXTENSION IF NOT EXISTS vector;

ALTER TABLE events ADD COLUMN electricity_group VARCHAR(3);
ALTER TABLE events ADD COLUMN category VARCHAR(256);
ALTER TABLE events ADD COLUMN closest_station VARCHAR(256);
ALTER TABLE events ADD COLUMN embedding vector(1024);

CREATE INDEX idx_events_embedding ON events USING hnsw (embedding vector_cosine_ops);
