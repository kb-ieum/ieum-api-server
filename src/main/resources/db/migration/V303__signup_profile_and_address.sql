-- 이슈 #36 회원가입 프로필. 주소 좌표는 ADDRESS가 소유하며 가입 시점에는 NULL일 수 있다.

ALTER TABLE "user"
    ADD COLUMN name TEXT;

CREATE TABLE address (
    address_id TEXT PRIMARY KEY,
    address_text TEXT NOT NULL,
    lat DOUBLE PRECISION,
    lng DOUBLE PRECISION
);

ALTER TABLE "user"
    ADD CONSTRAINT fk_user_home_address
        FOREIGN KEY (home_address_id) REFERENCES address (address_id);

COMMENT ON COLUMN address.lat IS '주소의 위도. 일정·방문 기능에서 좌표를 확정하기 전에는 NULL.';
COMMENT ON COLUMN address.lng IS '주소의 경도. 일정·방문 기능에서 좌표를 확정하기 전에는 NULL.';
