-- +goose Up
CREATE TABLE tmdb_cache (
    key        TEXT PRIMARY KEY,
    payload    JSONB NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX tmdb_cache_expires_at_idx ON tmdb_cache (expires_at);

-- +goose Down
DROP TABLE tmdb_cache;
