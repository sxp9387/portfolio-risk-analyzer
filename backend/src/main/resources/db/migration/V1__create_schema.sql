CREATE TABLE portfolios (
    id          UUID PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL
);

CREATE TABLE holdings (
    id            UUID PRIMARY KEY,
    portfolio_id  UUID           NOT NULL REFERENCES portfolios (id) ON DELETE CASCADE,
    symbol        VARCHAR(12)    NOT NULL,
    shares        NUMERIC(20, 6) NOT NULL CHECK (shares > 0),
    CONSTRAINT uq_holding_symbol UNIQUE (portfolio_id, symbol)
);

-- Weekly dividend-adjusted closes, cached so the free API quota is not spent twice.
CREATE TABLE price_history (
    symbol          VARCHAR(12)    NOT NULL,
    week_ending     DATE           NOT NULL,
    adjusted_close  NUMERIC(18, 6) NOT NULL CHECK (adjusted_close > 0),
    PRIMARY KEY (symbol, week_ending)
);

CREATE TABLE price_refreshes (
    symbol      VARCHAR(12) PRIMARY KEY,
    source      VARCHAR(20) NOT NULL,
    fetched_at  TIMESTAMPTZ NOT NULL
);
