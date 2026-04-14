CREATE TABLE transactions (
    id          SERIAL PRIMARY KEY,
    order_id    INTEGER        NOT NULL REFERENCES orders(id),
    asset_id    INTEGER        NOT NULL REFERENCES assets(id),
    order_type  VARCHAR(8)     NOT NULL,
    quantity    INTEGER        NOT NULL,
    price       NUMERIC(18,4) NOT NULL,
    executed_at TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);
