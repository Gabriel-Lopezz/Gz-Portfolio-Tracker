CREATE TABLE orders (
    id          SERIAL PRIMARY KEY,
    asset_id    INTEGER        NOT NULL REFERENCES assets(id),
    order_type  VARCHAR(8)     NOT NULL,
    quantity    INTEGER        NOT NULL CHECK (quantity > 0),
    price       NUMERIC(18,4) NOT NULL CHECK (price > 0),
    status      VARCHAR(16)   NOT NULL DEFAULT 'PENDING',
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    executed_at TIMESTAMPTZ
);
