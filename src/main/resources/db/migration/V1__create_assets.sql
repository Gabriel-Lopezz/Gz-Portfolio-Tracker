CREATE TABLE assets (
    id          SERIAL PRIMARY KEY,
    ticker      VARCHAR(16)  NOT NULL UNIQUE,
    name        VARCHAR(128) NOT NULL,
    asset_type  VARCHAR(32)  NOT NULL
);
