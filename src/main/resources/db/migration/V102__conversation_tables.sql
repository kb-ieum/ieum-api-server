-- 레인 A. CONVERSATION_SESSION / CONVERSATION_MESSAGE 영속 — docs/backend/03-database.md 6절.
--
-- ⚠️ 번호 주의: V101은 이슈 #2(PR #16, 미머지)가 이미 썼다. 이 파일은 main에서 새로 딴
--   브랜치라 로컬에는 V101이 없지만, 두 PR이 나중에 합쳐졌을 때 버전이 겹치지 않도록 V102로
--   맞춰뒀다.
--
-- 🔲 user_id / task_instance_id / step_id: 각각 USER(레인 C) · TASK_INSTANCE(레인 B) ·
--   TASK_STEP(레인 B) 테이블을 참조하지만 그 테이블들이 아직 마이그레이션되지 않았다.
--   실물 FK 제약은 그 이슈들에서 걸고, 지금은 값만 들고 있는 컬럼으로 둔다.

CREATE TABLE conversation_session (
    session_id  VARCHAR(64)   PRIMARY KEY,
    user_id     VARCHAR(64)   NOT NULL,
    started_at  TIMESTAMPTZ   NOT NULL,
    ended_at    TIMESTAMPTZ,
    status      VARCHAR(8)    NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'ended'))
);

CREATE TABLE conversation_message (
    message_id         VARCHAR(64)   PRIMARY KEY,
    session_id         VARCHAR(64)   NOT NULL REFERENCES conversation_session (session_id),
    turn_seq           INT           NOT NULL,
    sender             VARCHAR(16)   NOT NULL CHECK (sender IN ('user', 'assistant')),
    content            TEXT,
    status             VARCHAR(16)   CHECK (status IN ('processing', 'ready', 'failed')),
    requested_at       TIMESTAMPTZ   NOT NULL,
    completed_at       TIMESTAMPTZ,
    parsed_input       JSONB,
    signals            JSONB,
    trigger            VARCHAR(16)   CHECK (trigger IN ('utterance', 'help_request')),
    next_interface     JSONB,
    interface_outcome  JSONB,
    task_instance_id   VARCHAR(64),
    step_id            VARCHAR(64)
);

CREATE INDEX idx_conversation_message_session ON conversation_message (session_id);
