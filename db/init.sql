-- Tabela orders
CREATE TABLE orders (
  id BIGSERIAL PRIMARY KEY,
  customer_ref VARCHAR(80) NOT NULL,
  amount NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
  status VARCHAR(20) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Tabela outbox_events
CREATE TABLE outbox_events (
  id BIGSERIAL PRIMARY KEY,
  aggregate_id BIGINT NOT NULL REFERENCES orders(id),
  payload_json JSONB NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  idempotency_key UUID NOT NULL UNIQUE,
  attempts INT NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indice parcial: CREATE INDEX idx_outbox_pending ON outbox_events(created_at) WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_outbox_pending ON outbox_events (created_at) WHERE status = 'PENDING';