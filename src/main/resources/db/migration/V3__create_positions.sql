CREATE TABLE positions (
    id            SERIAL PRIMARY KEY,
    asset_id      INTEGER        NOT NULL UNIQUE REFERENCES assets(id),
    quantity      INTEGER        NOT NULL DEFAULT 0,
    avg_cost      NUMERIC(18,4) NOT NULL DEFAULT 0,
    current_price NUMERIC(18,4) NOT NULL DEFAULT 0,
    last_updated  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    version       BIGINT        NOT NULL DEFAULT 0
);
