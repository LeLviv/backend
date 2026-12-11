CREATE TABLE payments (
 id                       UUID PRIMARY KEY,
 user_id                  BIGINT NOT NULL,
 external_invoice_id      VARCHAR(255) UNIQUE,
 amount_kopiyok           BIGINT NOT NULL CHECK (amount_kopiyok > 0),
 currency                 INTEGER NOT NULL DEFAULT 980,
 status                   VARCHAR(32) NOT NULL DEFAULT 'PENDING',
 reference_type           VARCHAR(32) NOT NULL,
 reference_id             VARCHAR(100) NOT NULL,
 checkout_url             TEXT,
 description              VARCHAR(255),
 last_webhook_modified_at TIMESTAMPTZ,
 version                  BIGINT NOT NULL DEFAULT 0,
 created_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 updated_at               TIMESTAMPTZ NOT NULL DEFAULT NOW(),

 CONSTRAINT fk_payments_user
  FOREIGN KEY (user_id) REFERENCES users(id),

  CONSTRAINT chk_payments_status
   CHECK (status IN ('PENDING', 'PROCESSING', 'SUCCESS', 'FAILURE', 'EXPIRED', 'REVERSED')),

  CONSTRAINT chk_payments_reference_type
   CHECK (reference_type IN ('PARKING', 'FINE', 'LEOCARD'))
);


CREATE INDEX idx_payments_reference
    ON payments (reference_type, reference_id);

CREATE INDEX idx_payments_user_created
    ON payments (user_id, created_at DESC);

CREATE INDEX idx_payments_pending_reconciliation
    ON payments (created_at)
    WHERE status IN ('PENDING', 'PROCESSING');