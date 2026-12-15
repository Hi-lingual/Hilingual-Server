-- V22_add_user_apple_migration.sql
-- 모두 NULL 허용(기존 Google 유저 영향 X)
ALTER TABLE users
    ADD COLUMN apple_transfer_sub VARCHAR(255),
    ADD COLUMN apple_sub_legacy   VARCHAR(255),
    ADD COLUMN apple_migrated_at  TIMESTAMP(6);

-- transfer_sub 로 조회하는 경우만 쓰이므로, 값이 있는 row만 인덱싱
CREATE INDEX idx_users_apple_transfer_sub
    ON users (apple_transfer_sub)
    WHERE apple_transfer_sub IS NOT NULL;