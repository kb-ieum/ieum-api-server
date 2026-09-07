-- 레인 B. 확정 방문 예약과 예약이 점유하는 슬롯.
-- 값 출처: docs/backend/03-database.md 4절, docs/backend/07-channel-visit-schedule.md 6절.
-- USER/GUARDIAN은 V3xx 대역에서 만들어지므로 B 마이그레이션에서는 문자열 식별자만 보관한다.

CREATE TABLE reservation (
    reservation_id      VARCHAR(64) PRIMARY KEY,
    user_id             VARCHAR(64) NOT NULL,
    step_progress_id    VARCHAR(64) NOT NULL UNIQUE REFERENCES task_step_progress (progress_id),
    business_type       VARCHAR(32) NOT NULL,
    status              VARCHAR(16) NOT NULL DEFAULT 'reserved'
                        CHECK (status IN ('reserved', 'cancelled', 'completed')),
    reserved_at         TIMESTAMPTZ NOT NULL,
    visit_datetime      TIMESTAMPTZ NOT NULL,
    optimized_yn        BOOLEAN NOT NULL DEFAULT FALSE,
    optimization_reason VARCHAR(255),
    companion_yn        BOOLEAN NOT NULL DEFAULT FALSE,
    companion_contact   VARCHAR(64),
    guardian_id         VARCHAR(64),
    context_summary     TEXT,
    organization_notes  TEXT
);

CREATE TABLE reservation_slot (
    reservation_id VARCHAR(64) NOT NULL REFERENCES reservation (reservation_id),
    slot_id        VARCHAR(64) NOT NULL REFERENCES org_slot (slot_id),
    slot_order     INT NOT NULL,
    PRIMARY KEY (reservation_id, slot_id),
    UNIQUE (reservation_id, slot_order)
);

CREATE INDEX idx_reservation_user_status
    ON reservation (user_id, status);
CREATE INDEX idx_reservation_slot_slot
    ON reservation_slot (slot_id);
