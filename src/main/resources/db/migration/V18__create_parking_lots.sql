CREATE TABLE IF NOT EXISTS parking_lots (
    id                   BIGSERIAL PRIMARY KEY,
    external_uid         VARCHAR(32) NOT NULL UNIQUE,
    display_name         VARCHAR(255) NOT NULL UNIQUE,
    street               VARCHAR(160) NOT NULL,
    locator              VARCHAR(160),
    district             VARCHAR(64) NOT NULL,
    zone                 SMALLINT NOT NULL,
    hourly_rate_kopiykas BIGINT NOT NULL CHECK (hourly_rate_kopiykas > 0),
    opening_hours        VARCHAR(64) NOT NULL,
    lat                  DOUBLE PRECISION NOT NULL,
    lon                  DOUBLE PRECISION NOT NULL,
    total_spots          INTEGER NOT NULL CHECK (total_spots >= 0),
    disabled_spots       INTEGER NOT NULL CHECK (disabled_spots >= 0),
    operator_name        VARCHAR(255) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_parking_lots_street ON parking_lots (street);
CREATE INDEX IF NOT EXISTS idx_parking_lots_zone ON parking_lots (zone);

CREATE TABLE parking_sessions (
                                  id                 UUID PRIMARY KEY,
                                  user_id            BIGINT NOT NULL,
                                  vehicle_id         UUID,
                                  license_plate      VARCHAR(16) NOT NULL,
                                  vehicle_label      VARCHAR(64),
                                  parking_lot_id     BIGINT NOT NULL,
                                  status             VARCHAR(32) NOT NULL DEFAULT 'PENDING',
                                  start_time         TIMESTAMPTZ,
                                  end_time           TIMESTAMPTZ,
                                  total_paid_kopiyok BIGINT NOT NULL DEFAULT 0 CHECK (total_paid_kopiyok >= 0),
                                  version            BIGINT NOT NULL DEFAULT 0,
                                  created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                  updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                                  CONSTRAINT fk_parking_sessions_user
                                      FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
                                  CONSTRAINT fk_parking_sessions_vehicle
                                      FOREIGN KEY (vehicle_id) REFERENCES user_vehicles (id) ON DELETE SET NULL,
                                  CONSTRAINT fk_parking_sessions_lot
                                      FOREIGN KEY (parking_lot_id) REFERENCES parking_lots (id),
                                  CONSTRAINT chk_parking_sessions_status
                                      CHECK (status IN ('PENDING', 'ACTIVE', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX idx_parking_sessions_user_status
    ON parking_sessions (user_id, status);

CREATE INDEX idx_parking_sessions_vehicle_active
    ON parking_sessions (vehicle_id, end_time)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_parking_sessions_active_expiry
    ON parking_sessions (end_time)
    WHERE status = 'ACTIVE';

CREATE TABLE parking_orders (
                                id               UUID PRIMARY KEY,
                                session_id       UUID NOT NULL,
                                user_id          BIGINT NOT NULL,
                                order_type       VARCHAR(32) NOT NULL,
                                duration_minutes INTEGER NOT NULL CHECK (duration_minutes > 0),
                                amount_kopiyok   BIGINT NOT NULL CHECK (amount_kopiyok > 0),
                                status           VARCHAR(32) NOT NULL DEFAULT 'PENDING',
                                payment_id       UUID,
                                paid_at          TIMESTAMPTZ,
                                version          BIGINT NOT NULL DEFAULT 0,
                                created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                                CONSTRAINT fk_parking_orders_session
                                    FOREIGN KEY (session_id) REFERENCES parking_sessions (id) ON DELETE CASCADE,
                                CONSTRAINT fk_parking_orders_user
                                    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
                                CONSTRAINT fk_parking_orders_payment
                                    FOREIGN KEY (payment_id) REFERENCES payments (id),
                                CONSTRAINT chk_parking_orders_type
                                    CHECK (order_type IN ('INITIAL', 'EXTENSION')),
                                CONSTRAINT chk_parking_orders_status
                                    CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'REVERSED'))
);

CREATE INDEX idx_parking_orders_session
    ON parking_orders (session_id, created_at DESC);