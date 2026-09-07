-- 레인 B. 지점과 예약 슬롯 마스터.
-- 값 출처: docs/backend/03-database.md 4절, docs/backend/07-channel-visit-schedule.md 5절.
-- 실제 지점과 주간 운영 템플릿 값은 명세에서 확정된 뒤 별도 B 마이그레이션으로 시드한다.

CREATE TABLE place (
    place_id VARCHAR(64) PRIMARY KEY,
    name     VARCHAR(64),
    address  VARCHAR(255) NOT NULL,
    lat      DOUBLE PRECISION NOT NULL,
    lng      DOUBLE PRECISION NOT NULL
);

CREATE TABLE organization (
    org_id   VARCHAR(64) PRIMARY KEY,
    org_type VARCHAR(32) NOT NULL,
    name     VARCHAR(64) NOT NULL,
    place_id VARCHAR(64) NOT NULL REFERENCES place (place_id)
);

CREATE TABLE org_weekly_schedule (
    schedule_id          VARCHAR(64) PRIMARY KEY,
    org_id               VARCHAR(64) NOT NULL REFERENCES organization (org_id),
    day_of_week          INT NOT NULL,
    start_time           TIME NOT NULL,
    end_time             TIME NOT NULL,
    assigned_staff_count INT NOT NULL,
    slot_unit_minutes    INT NOT NULL,
    capacity_per_slot    INT NOT NULL
);

CREATE TABLE org_slot (
    slot_id         VARCHAR(64) PRIMARY KEY,
    org_id          VARCHAR(64) NOT NULL REFERENCES organization (org_id),
    schedule_id     VARCHAR(64) REFERENCES org_weekly_schedule (schedule_id),
    slot_date       DATE NOT NULL,
    start_time      TIME NOT NULL,
    end_time        TIME NOT NULL,
    capacity        INT NOT NULL,
    available_count INT NOT NULL
);

CREATE INDEX idx_organization_place
    ON organization (place_id);
CREATE INDEX idx_org_weekly_schedule_org_day
    ON org_weekly_schedule (org_id, day_of_week);
CREATE INDEX idx_org_slot_org_date_available
    ON org_slot (org_id, slot_date, available_count);
