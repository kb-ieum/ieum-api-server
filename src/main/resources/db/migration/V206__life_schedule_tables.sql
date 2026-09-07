-- 레인 B. 생활 일정과 일정 알림 발송 이력.
-- 값 출처: docs/backend/03-database.md 5절, docs/backend/07-channel-visit-schedule.md 7~8절.
-- USER/ACCOUNT/ADDRESS는 V3xx 대역에서 만들어지므로 B 마이그레이션에서는 식별자만 보관한다.

CREATE TABLE life_schedule (
    schedule_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    category TEXT NOT NULL,
    title TEXT NOT NULL,
    event_date DATE NOT NULL,
    event_time TIME,
    source TEXT NOT NULL CHECK (source IN ('auto', 'manual')),
    account_id TEXT,
    address_id TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE schedule_notification (
    notification_id TEXT PRIMARY KEY,
    schedule_id TEXT NOT NULL REFERENCES life_schedule (schedule_id) ON DELETE CASCADE,
    sent_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_life_schedule_user_date
    ON life_schedule (user_id, event_date, event_time, schedule_id);
CREATE INDEX idx_life_schedule_address_date
    ON life_schedule (address_id, event_date)
    WHERE address_id IS NOT NULL;
CREATE INDEX idx_schedule_notification_schedule_sent
    ON schedule_notification (schedule_id, sent_at);
