CREATE TABLE IF NOT EXISTS product_requests (
    request_id        TEXT PRIMARY KEY,
    idempotency_key   TEXT NOT NULL UNIQUE,
    operation_type    TEXT NOT NULL,
    status            TEXT NOT NULL DEFAULT 'PENDING',
    payload           TEXT NOT NULL,
    result_payload    TEXT,
    error_message     TEXT,
    created_at        INTEGER NOT NULL,
    updated_at        INTEGER NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_product_requests_idempotency_key ON product_requests(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_product_requests_status ON product_requests(status);
