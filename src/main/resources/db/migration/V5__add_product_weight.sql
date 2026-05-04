ALTER TABLE products ADD COLUMN weight INTEGER NOT NULL DEFAULT 0;
CREATE INDEX IF NOT EXISTS idx_products_weight ON products(weight DESC);
