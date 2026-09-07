-- 레인 B. CHN-03 업무/단계/action 진행 상태.
-- USER 테이블은 레인 C에서 아직 생성되지 않아 user_id는 FK 없이 값만 보관한다.
-- 필드 값은 ACTION_PROGRESS.field_values 한 곳에만 저장한다.

CREATE TABLE task_instance (
    instance_id     VARCHAR(64) PRIMARY KEY,
    user_id         VARCHAR(64) NOT NULL,
    task_type_id    VARCHAR(32) NOT NULL REFERENCES task_type (task_type_id),
    session_id      VARCHAR(64) REFERENCES conversation_session (session_id),
    status          VARCHAR(16) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL,
    completed_at    TIMESTAMPTZ,
    current_step_id VARCHAR(64) REFERENCES task_step (step_id)
);

CREATE TABLE task_step_progress (
    progress_id  VARCHAR(64) PRIMARY KEY,
    instance_id  VARCHAR(64) NOT NULL REFERENCES task_instance (instance_id),
    step_id      VARCHAR(64) NOT NULL REFERENCES task_step (step_id),
    status       VARCHAR(16) NOT NULL,
    completed_at TIMESTAMPTZ,
    UNIQUE (instance_id, step_id)
);

CREATE TABLE action_progress (
    action_progress_id VARCHAR(64) PRIMARY KEY,
    step_progress_id   VARCHAR(64) NOT NULL REFERENCES task_step_progress (progress_id),
    action_id          VARCHAR(64) NOT NULL REFERENCES action_master (action_id),
    status             VARCHAR(16) NOT NULL,
    field_values       JSONB       NOT NULL DEFAULT '{}'::jsonb,
    result             VARCHAR(16),
    created_at         TIMESTAMPTZ NOT NULL,
    completed_at       TIMESTAMPTZ,
    UNIQUE (step_progress_id, action_id)
);

CREATE INDEX idx_task_instance_user_status
    ON task_instance (user_id, status);
CREATE INDEX idx_task_step_progress_instance_status
    ON task_step_progress (instance_id, status);
CREATE INDEX idx_action_progress_step
    ON action_progress (step_progress_id);

