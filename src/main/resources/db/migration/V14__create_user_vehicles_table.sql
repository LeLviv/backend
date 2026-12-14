CREATE TABLE user_vehicles (
 id UUID PRIMARY KEY,
 user_id BIGINT NOT NULL,
 license_plate VARCHAR(16) NOT NULL,
 label VARCHAR(64),
 created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

 CONSTRAINT fk_user_vehicles_user
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,

 CONSTRAINT uq_user_vehicles_user_plate
  UNIQUE (user_id, license_plate),

 CONSTRAINT chk_user_vehicles_plate_length
  CHECK (char_length(trim(license_plate)) >= 3)
);

CREATE INDEX idx_user_vehicles_plate
 ON user_vehicles (license_plate);