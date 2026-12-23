-- Quan ly nhan vien (SRS muc 5.10, BR-20).
-- full_name: NULL voi khach hang (ten nam o bang customer) va voi nhan vien tao tu bien moi truong.
ALTER TABLE app_user
    ADD COLUMN full_name VARCHAR(100),
    ADD COLUMN status    VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',
    ADD CONSTRAINT ck_app_user_status CHECK (status IN ('ACTIVE', 'DISABLED')),
    -- Chi khoa duoc TELLER: khoa nham ADMIN thi khong con ai mo lai duoc
    ADD CONSTRAINT ck_app_user_disabled_teller CHECK (status = 'ACTIVE' OR role = 'TELLER');
