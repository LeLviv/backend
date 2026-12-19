CREATE TABLE fines (
                       id                 UUID PRIMARY KEY,
                       fine_number        VARCHAR(64) NOT NULL UNIQUE,
                       fine_type          VARCHAR(32) NOT NULL,
                       license_plate      VARCHAR(16),
                       amount_kopiyok     BIGINT NOT NULL CHECK (amount_kopiyok > 0),
                       status             VARCHAR(32) NOT NULL DEFAULT 'UNPAID',
                       violation_title    VARCHAR(256) NOT NULL,
                       violation_details  TEXT,
                       article_code       VARCHAR(64),
                       location           VARCHAR(256),
                       issued_at          TIMESTAMPTZ NOT NULL,
                       discount_until     TIMESTAMPTZ,
                       due_date           TIMESTAMPTZ,
                       paid_at            TIMESTAMPTZ,
                       payment_id         UUID,
                       version            BIGINT NOT NULL DEFAULT 0,
                       created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                       updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                       CONSTRAINT fk_fines_payment
                           FOREIGN KEY (payment_id) REFERENCES payments(id),

                       CONSTRAINT chk_fines_type
                           CHECK (fine_type IN ('PARKING', 'TRAFFIC_RULES', 'PUBLIC_TRANSPORT', 'OTHER')),

                       CONSTRAINT chk_fines_status
                           CHECK (status IN ('UNPAID', 'PAID', 'CANCELLED')),

                       CONSTRAINT chk_fines_plate_for_vehicle_types
                           CHECK (fine_type NOT IN ('PARKING', 'TRAFFIC_RULES') OR license_plate IS NOT NULL),

                       CONSTRAINT chk_fines_plate_length
                           CHECK (license_plate IS NULL OR char_length(trim(license_plate)) >= 3)
);

CREATE INDEX idx_fines_plate_issued
    ON fines (license_plate, issued_at DESC)
    WHERE license_plate IS NOT NULL;

CREATE INDEX idx_fines_status
    ON fines (status);