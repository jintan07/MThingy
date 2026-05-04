CREATE TABLE IF NOT EXISTS model (
    id   INTEGER PRIMARY KEY,
    name TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS samples (
    id          TEXT PRIMARY KEY,
    data        TEXT NOT NULL,
    category    TEXT NOT NULL,
    created_at  INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_samples_category ON samples(category);
CREATE INDEX IF NOT EXISTS idx_samples_created_at ON samples(created_at);

CREATE TABLE IF NOT EXISTS client_quotas (
    client_key      TEXT PRIMARY KEY,
    requests_count  INTEGER NOT NULL DEFAULT 0,
    window_start    INTEGER NOT NULL,
    last_updated    INTEGER NOT NULL
);
