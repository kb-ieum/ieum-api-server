-- 레인 B. CHN-02 정적 프로필과 업무유형별 성공률.
-- 값 출처: docs/backend/03-database.md, ieum-spec/shared/07-constants.md 3~4절.
-- USER는 V3xx에서 생성되므로 user_id는 다른 B 마이그레이션과 같이 값으로만 보관한다.

CREATE TABLE personalization_profile (
    user_id                TEXT PRIMARY KEY,
    signup_date            DATE NOT NULL,
    total_sessions         INT,
    total_completed_tasks  INT NOT NULL CHECK (total_completed_tasks >= 0),
    recent_30d_frequency   INT NOT NULL CHECK (recent_30d_frequency >= 0)
);

CREATE TABLE task_type_success_rate (
    user_id       TEXT NOT NULL,
    task_type_id  VARCHAR(32) NOT NULL REFERENCES task_type (task_type_id),
    success_rate  DOUBLE PRECISION NOT NULL CHECK (success_rate BETWEEN 0 AND 1),
    PRIMARY KEY (user_id, task_type_id)
);

INSERT INTO personalization_profile
    (user_id, signup_date, total_sessions, total_completed_tasks, recent_30d_frequency)
VALUES
    ('us_demo_a', CURRENT_DATE - 180, NULL, 42, 14),
    ('us_demo_b', CURRENT_DATE - 60,  NULL, 9,  4),
    ('us_demo_c', CURRENT_DATE - 3,   NULL, 0,  1);

INSERT INTO task_type_success_rate (user_id, task_type_id, success_rate)
VALUES
    ('us_demo_a', 'FR-S-FIN-04', 0.90),
    ('us_demo_b', 'FR-S-FIN-04', 0.60);
