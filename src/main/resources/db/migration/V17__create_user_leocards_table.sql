CREATE TABLE user_leocards (
                               id              UUID PRIMARY KEY,
                               user_id         BIGINT NOT NULL,
                               card_number     VARCHAR(32) NOT NULL,
                               label           VARCHAR(64),
                               balance_kopiyok BIGINT NOT NULL DEFAULT 0,
                               created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                               updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                               CONSTRAINT fk_user_leocards_user
                                   FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,

                               CONSTRAINT uq_user_leocards_user_number
                                   UNIQUE (user_id, card_number),

                               CONSTRAINT chk_user_leocards_number_length
                                   CHECK (char_length(trim(card_number)) >= 8),

                               CONSTRAINT chk_user_leocards_balance_non_negative
                                   CHECK (balance_kopiyok >= 0)
);

CREATE INDEX idx_user_leocards_user_created
    ON user_leocards (user_id, created_at DESC);

CREATE TABLE leocard_topups (
                                id             UUID PRIMARY KEY,
                                leocard_id     UUID,
                                user_id        BIGINT NOT NULL,
                                payment_id     UUID UNIQUE,
                                amount_kopiyok BIGINT NOT NULL,
                                status         VARCHAR(32) NOT NULL DEFAULT 'PENDING',
                                created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                                updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),

                                CONSTRAINT fk_leocard_topups_card
                                    FOREIGN KEY (leocard_id) REFERENCES user_leocards(id) ON DELETE SET NULL,

                                CONSTRAINT fk_leocard_topups_user
                                    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,

                                CONSTRAINT chk_leocard_topups_amount_positive
                                    CHECK (amount_kopiyok > 0),

                                CONSTRAINT chk_leocard_topups_status
                                    CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED', 'REVERSED'))
);

CREATE INDEX idx_leocard_topups_card_created
    ON leocard_topups (leocard_id, created_at DESC);