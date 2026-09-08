-- 이음(ieum-api-server) 스키마 통합본.
-- 레인별로 누적되던 V1xx(A)/V2xx(B)/V3xx(C) 마이그레이션을 하나로 합쳤다.
-- (해커톤 진행 중 팀 결정: "명세대로 누적하지 말고 하나로 정리" — 2026-09-08)
--
-- ★ 이 파일과 함께 LIFE_01_SCHEDULE의 field_schema에 time·place 선택 필드를 추가했다.
--   근거: ieum-spec/shared/06-actions-and-fields.md FR-S-LIFE-01 행 — `title` `date` `time?` `place?`.
--   기존 시드(V101/V103)는 title·date만 있어 PATCH로 time/place를 보내도 무시되는 문제가 있었다.
--
-- 원본 파일(참고용, 더 이상 적용되지 않음): V101~V103(레인 A) · V201~V207(레인 B) · V301~V306(레인 C)

-- ════════════════════════════════════════════════════════════════════════
-- 레인 A — ACTION_MASTER 레지스트리 (구 V101)
-- ════════════════════════════════════════════════════════════════════════

CREATE TABLE action_master (
    action_id             VARCHAR(64)  PRIMARY KEY,
    family                VARCHAR(16)  NOT NULL CHECK (family IN ('GATE', 'TASK_STEP')),
    label                 VARCHAR(64)  NOT NULL,
    field_schema           JSONB,
    difficulty_weight     INT          NOT NULL,
    failure_mode          VARCHAR(16)  CHECK (failure_mode IN ('sync_4xx', 'envelope')),
    feasible              CHAR(1)      NOT NULL CHECK (feasible IN ('Y', 'N')),
    default_duration_sec  INT          NOT NULL,
    voice_confirm         BOOLEAN      NOT NULL DEFAULT FALSE
);

-- ── 게이트 6종 (family = 'GATE') ─────────────────────────────────────────────
INSERT INTO action_master
    (action_id, family, label, field_schema, difficulty_weight, failure_mode, feasible, default_duration_sec, voice_confirm)
VALUES
    ('SELF_AUTH',    'GATE', '본인 확인',   NULL,                                                     2, 'sync_4xx', 'Y', 15,  FALSE),
    ('PHONE_VERIFY', 'GATE', '전화번호 확인', NULL,                                                    5, 'sync_4xx', 'Y', 60,  FALSE),
    ('PLACE_SEARCH', 'GATE', '지점 찾기',   '[{"key":"candidate","type":"choice","required":true}]'::jsonb, 0, 'envelope', 'Y', 45, FALSE),
    ('CERT_AUTH',    'GATE', '인증서 확인', NULL,                                                     8, NULL,        'N', 120, FALSE),
    ('VIDEO_CALL',   'GATE', '화상통화 확인', NULL,                                                    9, NULL,        'N', 180, FALSE),
    ('E_SIGNATURE',  'GATE', '서명하기',    NULL,                                                     7, NULL,        'N', 40,  FALSE);

-- ── 업무 단계 17종 (family = 'TASK_STEP') ────────────────────────────────────
INSERT INTO action_master
    (action_id, family, label, field_schema, difficulty_weight, failure_mode, feasible, default_duration_sec, voice_confirm)
VALUES
    ('FIN_01_INQUIRY_ACCOUNT',   'TASK_STEP', '계좌 조회',       NULL, 0, 'envelope', 'Y', 0, FALSE),
    ('FIN_02_INQUIRY_CARD',      'TASK_STEP', '카드 조회',       NULL, 0, 'envelope', 'Y', 0, FALSE),
    ('FIN_03_INQUIRY_INSURANCE', 'TASK_STEP', '보험 조회',       NULL, 0, 'envelope', 'Y', 0, FALSE),
    ('FIN_04_TRANSFER',          'TASK_STEP', '돈 보내기',
        '[{"key":"recipient","type":"ref","required":true},{"key":"amount","type":"money","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, FALSE),
    ('FIN_05_BILLPAY',           'TASK_STEP', '공과금 내기',
        '[{"key":"payee","type":"ref","required":true},{"key":"amount","type":"money","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, FALSE),
    ('FIN_06_AUTOPAY',           'TASK_STEP', '자동이체 등록',
        '[{"key":"payee","type":"ref","required":true},{"key":"amount","type":"money","required":true},{"key":"cycle","type":"enum","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, FALSE),
    ('FIN_07_REISSUE_APPLY',     'TASK_STEP', '통장 재발급 신청', NULL, 0, 'envelope', 'Y', 0, FALSE),
    ('FIN_07_REISSUE_PICKUP',    'TASK_STEP', '통장 수령',       NULL, 0, NULL,        'N', 0, FALSE),
    ('FIN_08_CONSULT_PRODUCT',   'TASK_STEP', '상품 상담 예약',   NULL, 0, NULL,        'N', 0, FALSE),
    ('FIN_09_CONSULT_LOAN',      'TASK_STEP', '대출 상담 예약',   NULL, 0, NULL,        'N', 0, FALSE),
    ('FIN_10_CONSULT_GENERAL',   'TASK_STEP', '창구 상담 예약',   NULL, 0, NULL,        'N', 0, FALSE),
    ('FIN_11_FAVORITE',          'TASK_STEP', '즐겨찾는 수취인 등록',
        '[{"key":"alias","type":"text","required":true},{"key":"account_number","type":"account_no","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, FALSE),
    ('FIN_12_MAIN_ACCOUNT',      'TASK_STEP', '대표 계좌 바꾸기',
        '[{"key":"account","type":"ref","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, FALSE),
    ('FIN_13_CANCEL_RESERVATION','TASK_STEP', '예약 취소',
        '[{"key":"reservation","type":"ref","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, FALSE),
    ('FIN_14_GUIDE',             'TASK_STEP', '금융 업무 안내',   NULL, 0, 'envelope', 'Y', 0, FALSE),
    ('LIFE_01_SCHEDULE',         'TASK_STEP', '일정 등록',
        '[{"key":"title","type":"text","required":true},{"key":"date","type":"date","required":true},{"key":"time","type":"time","required":false},{"key":"place","type":"place","required":false}]'::jsonb,
        0, 'envelope', 'Y', 0, TRUE),
    ('LIFE_04_SCHEDULE_EDIT',    'TASK_STEP', '일정 수정',
        '[{"key":"schedule","type":"ref","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, TRUE);

-- ════════════════════════════════════════════════════════════════════════
-- 레인 A — CONVERSATION_SESSION / CONVERSATION_MESSAGE (구 V102)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 A — ACTION_MASTER 필드 라벨 (구 V103) — ★ LIFE_01_SCHEDULE에 time·place 추가
-- ════════════════════════════════════════════════════════════════════════

UPDATE action_master SET field_schema =
    '[{"key":"candidate","label":"후보 지점","type":"choice","required":true}]'::jsonb
    WHERE action_id = 'PLACE_SEARCH';

UPDATE action_master SET field_schema =
    '[{"key":"recipient","label":"받는 분","type":"ref","required":true},
      {"key":"amount","label":"보낼 금액","type":"money","required":true}]'::jsonb
    WHERE action_id = 'FIN_04_TRANSFER';

UPDATE action_master SET field_schema =
    '[{"key":"payee","label":"받는 곳","type":"ref","required":true},
      {"key":"amount","label":"보낼 금액","type":"money","required":true}]'::jsonb
    WHERE action_id = 'FIN_05_BILLPAY';

UPDATE action_master SET field_schema =
    '[{"key":"payee","label":"받는 곳","type":"ref","required":true},
      {"key":"amount","label":"보낼 금액","type":"money","required":true},
      {"key":"cycle","label":"보내는 주기","type":"enum","required":true}]'::jsonb
    WHERE action_id = 'FIN_06_AUTOPAY';

UPDATE action_master SET field_schema =
    '[{"key":"alias","label":"별칭","type":"text","required":true},
      {"key":"account_number","label":"계좌번호","type":"account_no","required":true}]'::jsonb
    WHERE action_id = 'FIN_11_FAVORITE';

UPDATE action_master SET field_schema =
    '[{"key":"account","label":"계좌","type":"ref","required":true}]'::jsonb
    WHERE action_id = 'FIN_12_MAIN_ACCOUNT';

UPDATE action_master SET field_schema =
    '[{"key":"reservation","label":"예약","type":"ref","required":true}]'::jsonb
    WHERE action_id = 'FIN_13_CANCEL_RESERVATION';

UPDATE action_master SET field_schema =
    '[{"key":"title","label":"제목","type":"text","required":true},
      {"key":"date","label":"날짜","type":"date","required":true},
      {"key":"time","label":"시간","type":"time","required":false},
      {"key":"place","label":"장소","type":"place","required":false}]'::jsonb
    WHERE action_id = 'LIFE_01_SCHEDULE';

UPDATE action_master SET field_schema =
    '[{"key":"schedule","label":"일정","type":"ref","required":true}]'::jsonb
    WHERE action_id = 'LIFE_04_SCHEDULE_EDIT';

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — TASK_TYPE / TASK_STEP / TASK_STEP_GATE 마스터·시드 (구 V201)
-- ════════════════════════════════════════════════════════════════════════

CREATE TABLE task_type (
    task_type_id  VARCHAR(32) PRIMARY KEY,
    domain        VARCHAR(8)  NOT NULL,
    bank_name     VARCHAR(32),
    name          VARCHAR(64) NOT NULL
);

CREATE TABLE task_step (
    step_id                         VARCHAR(64) PRIMARY KEY,
    task_type_id                    VARCHAR(32) NOT NULL REFERENCES task_type (task_type_id),
    step_order                      INT         NOT NULL,
    name                            VARCHAR(64) NOT NULL,
    precondition_step_id            VARCHAR(64) REFERENCES task_step (step_id),
    action_id                       VARCHAR(64) NOT NULL REFERENCES action_master (action_id),
    physical_delivery_method        VARCHAR(32) NOT NULL,
    document_signature_requirement VARCHAR(32) NOT NULL,
    expected_duration_min           INT         NOT NULL,
    UNIQUE (task_type_id, step_order),
    UNIQUE (action_id)
);

CREATE TABLE task_step_gate (
    step_id   VARCHAR(64) NOT NULL REFERENCES task_step (step_id),
    action_id VARCHAR(64) NOT NULL REFERENCES action_master (action_id),
    PRIMARY KEY (step_id, action_id)
);

INSERT INTO task_type (task_type_id, domain, bank_name, name)
VALUES
    ('FR-S-FIN-01',  'FIN',  '국민은행', '계좌 조회'),
    ('FR-S-FIN-02',  'FIN',  '국민은행', '카드 이용내역 조회'),
    ('FR-S-FIN-03',  'FIN',  '국민은행', '보험 가입현황 조회'),
    ('FR-S-FIN-04',  'FIN',  '국민은행', '송금'),
    ('FR-S-FIN-05',  'FIN',  '국민은행', '공과금 납부'),
    ('FR-S-FIN-06',  'FIN',  '국민은행', '자동이체 등록/변경/해지'),
    ('FR-S-FIN-07',  'FIN',  '국민은행', '통장 재발급'),
    ('FR-S-FIN-08',  'FIN',  '국민은행', '예금만기·상속신탁 상담 예약'),
    ('FR-S-FIN-09',  'FIN',  '국민은행', '대출 상담 예약'),
    ('FR-S-FIN-10',  'FIN',  '국민은행', '신규 보험 가입 상담 예약'),
    ('FR-S-FIN-11',  'FIN',  '국민은행', '즐겨찾는 수취인 등록/관리'),
    ('FR-S-FIN-12',  'FIN',  '국민은행', '대표 계좌 등록/변경'),
    ('FR-S-FIN-13',  'FIN',  '국민은행', '대면 업무 예약 취소'),
    ('FR-S-FIN-14',  'FIN',  '국민은행', '금융 업무 안내'),
    ('FR-S-LIFE-01', 'LIFE', NULL,       '생활 일정 등록'),
    ('FR-S-LIFE-04', 'LIFE', NULL,       '생활 일정 수정/삭제');

INSERT INTO task_step
    (step_id, task_type_id, step_order, name, precondition_step_id, action_id,
     physical_delivery_method, document_signature_requirement, expected_duration_min)
VALUES
    ('st_fin_01_1',  'FR-S-FIN-01',  1, '계좌 조회',                 NULL, 'FIN_01_INQUIRY_ACCOUNT',
     '불필요', '불필요', 0),
    ('st_fin_02_1',  'FR-S-FIN-02',  1, '카드 이용내역 조회',         NULL, 'FIN_02_INQUIRY_CARD',
     '불필요', '불필요', 0),
    ('st_fin_03_1',  'FR-S-FIN-03',  1, '보험 가입현황 조회',         NULL, 'FIN_03_INQUIRY_INSURANCE',
     '불필요', '불필요', 0),
    ('st_fin_04_1',  'FR-S-FIN-04',  1, '송금',                      NULL, 'FIN_04_TRANSFER',
     '불필요', '불필요', 0),
    ('st_fin_05_1',  'FR-S-FIN-05',  1, '공과금 납부',               NULL, 'FIN_05_BILLPAY',
     '불필요', '불필요', 0),
    ('st_fin_06_1',  'FR-S-FIN-06',  1, '자동이체 등록/변경/해지',    NULL, 'FIN_06_AUTOPAY',
     '불필요', '불필요', 0),
    ('st_fin_07_1',  'FR-S-FIN-07',  1, '통장 재발급 신청',           NULL, 'FIN_07_REISSUE_APPLY',
     '불필요', '불필요', 0),
    ('st_fin_07_2',  'FR-S-FIN-07',  2, '통장 실물 수령',   'st_fin_07_1', 'FIN_07_REISSUE_PICKUP',
     '본인직접수령필수', '불필요', 10),
    ('st_fin_08_1',  'FR-S-FIN-08',  1, '예금만기·상속신탁 상담',     NULL, 'FIN_08_CONSULT_PRODUCT',
     '불필요', '불필요', 30),
    ('st_fin_09_1',  'FR-S-FIN-09',  1, '대출 상담',                  NULL, 'FIN_09_CONSULT_LOAN',
     '불필요', '불필요', 45),
    ('st_fin_10_1',  'FR-S-FIN-10',  1, '신규 보험 가입 상담',        NULL, 'FIN_10_CONSULT_GENERAL',
     '불필요', '불필요', 30),
    ('st_fin_11_1',  'FR-S-FIN-11',  1, '즐겨찾는 수취인 등록/관리', NULL, 'FIN_11_FAVORITE',
     '불필요', '불필요', 0),
    ('st_fin_12_1',  'FR-S-FIN-12',  1, '대표 계좌 등록/변경',        NULL, 'FIN_12_MAIN_ACCOUNT',
     '불필요', '불필요', 0),
    ('st_fin_13_1',  'FR-S-FIN-13',  1, '대면 업무 예약 취소',        NULL, 'FIN_13_CANCEL_RESERVATION',
     '불필요', '불필요', 0),
    ('st_fin_14_1',  'FR-S-FIN-14',  1, '금융 업무 안내',             NULL, 'FIN_14_GUIDE',
     '불필요', '불필요', 0),
    ('st_life_01_1', 'FR-S-LIFE-01', 1, '생활 일정 등록',             NULL, 'LIFE_01_SCHEDULE',
     '불필요', '불필요', 0),
    ('st_life_04_1', 'FR-S-LIFE-04', 1, '생활 일정 수정/삭제',        NULL, 'LIFE_04_SCHEDULE_EDIT',
     '불필요', '불필요', 0);

INSERT INTO task_step_gate (step_id, action_id)
VALUES
    ('st_fin_01_1', 'SELF_AUTH'),
    ('st_fin_02_1', 'SELF_AUTH'),
    ('st_fin_03_1', 'SELF_AUTH'),
    ('st_fin_04_1', 'SELF_AUTH'),
    ('st_fin_05_1', 'SELF_AUTH'),
    ('st_fin_06_1', 'SELF_AUTH'),
    ('st_fin_07_1', 'SELF_AUTH');

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — CHN-03 업무/단계/action 진행 상태 (구 V202)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — 지점·예약 슬롯 마스터 (구 V203)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — 지점 시드 (구 V204)
-- ════════════════════════════════════════════════════════════════════════

INSERT INTO place (place_id, name, address, lat, lng)
VALUES
    ('pl_org_1', 'KB국민은행 울진지점', '경상북도 울진군 울진읍 울진중앙로 138-8', 36.9939106, 129.4020051);

INSERT INTO organization (org_id, org_type, name, place_id)
VALUES
    ('org_1', 'bank_branch', 'KB국민은행 울진지점', 'pl_org_1');

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — 확정 방문 예약 (구 V205)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — 생활 일정·알림 이력 (구 V206)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 B — CHN-02 정적 프로필·업무유형별 성공률 (구 V207)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 C — 인증 영속 구조 (구 V301)
-- ════════════════════════════════════════════════════════════════════════

CREATE TABLE "user" (
    user_id TEXT PRIMARY KEY,
    phone_number TEXT NOT NULL,
    signup_at TIMESTAMPTZ NOT NULL,
    representative_account_id TEXT,
    home_address_id TEXT
);

CREATE TABLE device (
    device_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    registered_at TIMESTAMPTZ NOT NULL,
    last_sensitive_auth_at TIMESTAMPTZ
);

CREATE TABLE auth_credential (
    credential_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    device_id TEXT NOT NULL REFERENCES device (device_id),
    credential_type TEXT NOT NULL CHECK (credential_type IN ('PIN', 'BIOMETRIC')),
    credential_key TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    last_used_at TIMESTAMPTZ
);

CREATE TABLE auth_session (
    session_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    device_id TEXT NOT NULL REFERENCES device (device_id),
    access_token_hash TEXT NOT NULL,
    refresh_token_hash TEXT NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ
);

COMMENT ON COLUMN auth_credential.credential_key IS
    'PIN은 BCrypt 해시만 저장한다. BIOMETRIC은 X.509 DER 공개키를 패딩 없는 Base64URL로 저장한다. 개인키와 생체정보는 저장하지 않는다.';
COMMENT ON COLUMN device.last_sensitive_auth_at IS
    '기기별 마지막 민감정보 재인증 시각. 최초 인증 전에는 NULL이다.';
COMMENT ON COLUMN auth_session.expires_at IS
    'Refresh Token 만료 시각. Access Token 만료 시각은 JWT에 포함한다.';

-- ════════════════════════════════════════════════════════════════════════
-- 레인 C — 인증 제약조건 (구 V302)
-- ════════════════════════════════════════════════════════════════════════

ALTER TABLE "user"
    ADD CONSTRAINT uq_user_phone_number UNIQUE (phone_number);

ALTER TABLE device
    ADD CONSTRAINT uq_device_id_user_id UNIQUE (device_id, user_id);

ALTER TABLE auth_credential
    ADD CONSTRAINT uq_auth_credential_device_type UNIQUE (device_id, credential_type),
    ADD CONSTRAINT fk_auth_credential_device_owner
        FOREIGN KEY (device_id, user_id) REFERENCES device (device_id, user_id);

ALTER TABLE auth_session
    ADD CONSTRAINT uq_auth_session_access_token_hash UNIQUE (access_token_hash),
    ADD CONSTRAINT uq_auth_session_refresh_token_hash UNIQUE (refresh_token_hash),
    ADD CONSTRAINT fk_auth_session_device_owner
        FOREIGN KEY (device_id, user_id) REFERENCES device (device_id, user_id);

-- ════════════════════════════════════════════════════════════════════════
-- 레인 C — 회원가입 프로필·주소 (구 V303)
-- ════════════════════════════════════════════════════════════════════════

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

-- ════════════════════════════════════════════════════════════════════════
-- 레인 C — 금융 영속 구조 (구 V304)
-- ════════════════════════════════════════════════════════════════════════

CREATE TABLE account_consent (
    consent_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    consent_type TEXT NOT NULL CHECK (consent_type IN ('inquiry', 'transfer')),
    consented_at TIMESTAMPTZ NOT NULL,
    consent_expires_at TIMESTAMPTZ,
    status TEXT NOT NULL CHECK (status IN ('active', 'expired', 'revoked'))
);

CREATE TABLE account (
    account_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    last_synced_consent_id TEXT REFERENCES account_consent (consent_id),
    bank_name TEXT NOT NULL,
    account_number_masked TEXT NOT NULL,
    account_type TEXT NOT NULL,
    balance NUMERIC NOT NULL,
    is_representative BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

ALTER TABLE "user"
    ADD CONSTRAINT fk_user_representative_account
        FOREIGN KEY (representative_account_id) REFERENCES account (account_id);

CREATE TABLE "transaction" (
    transaction_id TEXT PRIMARY KEY,
    account_id TEXT NOT NULL REFERENCES account (account_id),
    task_instance_id TEXT REFERENCES task_instance (instance_id),
    idempotency_key TEXT UNIQUE,
    status TEXT NOT NULL CHECK (status IN ('pending', 'completed', 'failed', 'unknown')),
    transaction_type TEXT NOT NULL CHECK (transaction_type IN ('입금', '출금', '이체')),
    amount NUMERIC NOT NULL,
    counterparty_name TEXT,
    memo TEXT,
    transacted_at TIMESTAMPTZ NOT NULL,
    balance_after NUMERIC,
    CONSTRAINT ck_transaction_completed_balance
        CHECK (status = 'completed' OR balance_after IS NULL)
);

CREATE TABLE autotransfer_rule (
    rule_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    target_org TEXT NOT NULL,
    amount NUMERIC NOT NULL,
    cycle TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('active', 'cancelled')),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE favorite_recipient (
    favorite_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    alias TEXT NOT NULL,
    account_number TEXT NOT NULL,
    bank_name TEXT NOT NULL,
    holder_name TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, alias)
);

CREATE TABLE card (
    card_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    card_company TEXT NOT NULL,
    card_name TEXT NOT NULL,
    card_number_masked TEXT NOT NULL,
    payment_due_day INTEGER NOT NULL CHECK (payment_due_day BETWEEN 1 AND 31),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE card_transaction (
    card_tx_id TEXT PRIMARY KEY,
    card_id TEXT NOT NULL REFERENCES card (card_id),
    merchant_name TEXT NOT NULL,
    amount NUMERIC NOT NULL,
    approved_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE insurance_policy (
    policy_id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES "user" (user_id),
    insurer_name TEXT NOT NULL,
    product_name TEXT NOT NULL,
    premium_amount NUMERIC NOT NULL,
    payment_status TEXT NOT NULL CHECK (payment_status IN ('정상납입', '연체', '납입완료')),
    next_payment_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_account_user ON account (user_id);
CREATE INDEX idx_account_consent_user_type ON account_consent (user_id, consent_type, status);
CREATE INDEX idx_transaction_account_date ON "transaction" (account_id, transacted_at DESC);
CREATE INDEX idx_card_user ON card (user_id);
CREATE INDEX idx_card_transaction_card_date ON card_transaction (card_id, approved_at DESC);
CREATE INDEX idx_insurance_policy_user ON insurance_policy (user_id);

-- ════════════════════════════════════════════════════════════════════════
-- 레인 C — 데모 금융 목데이터 (구 V305)
-- ════════════════════════════════════════════════════════════════════════

INSERT INTO "user" (user_id, phone_number, name, signup_at)
VALUES
    ('us_demo_a', '01011110001', '박정순', CURRENT_TIMESTAMP),
    ('us_demo_b', '01011110002', '김순자', CURRENT_TIMESTAMP),
    ('us_demo_c', '01011110003', '이말녀', CURRENT_TIMESTAMP)
ON CONFLICT (phone_number) DO NOTHING;

INSERT INTO account_consent
    (consent_id, user_id, consent_type, consented_at, consent_expires_at, status)
SELECT 'consent_' || suffix || '_' || consent_type, u.user_id, consent_type,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP + INTERVAL '1 year', 'active'
FROM (VALUES
    ('01011110001', 'a'), ('01011110002', 'b'), ('01011110003', 'c')
) persona(phone_number, suffix)
JOIN "user" u USING (phone_number)
CROSS JOIN (VALUES ('inquiry'), ('transfer')) types(consent_type);

INSERT INTO account
    (account_id, user_id, last_synced_consent_id, bank_name, account_number_masked,
     account_type, balance, is_representative, created_at, updated_at)
SELECT 'ac_demo_' || suffix, u.user_id, 'consent_' || suffix || '_inquiry',
       '국민은행', account_number, '입출금', 320000, TRUE,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('01011110001', 'a', '1234-**-****01'),
    ('01011110002', 'b', '1234-**-****02'),
    ('01011110003', 'c', '1234-**-****03')
) persona(phone_number, suffix, account_number)
JOIN "user" u USING (phone_number);

UPDATE "user" u
SET representative_account_id = a.account_id
FROM account a
WHERE a.user_id = u.user_id AND a.is_representative;

INSERT INTO "transaction"
    (transaction_id, account_id, task_instance_id, idempotency_key, status,
     transaction_type, amount, counterparty_name, memo, transacted_at, balance_after)
SELECT 'tx_demo_' || suffix || '_' || tx_no, 'ac_demo_' || suffix,
       NULL, NULL, 'completed', tx_type, amount, counterparty, NULL,
       CURRENT_TIMESTAMP - days_ago * INTERVAL '1 day', balance_after
FROM (VALUES ('a'), ('b'), ('c')) persona(suffix)
CROSS JOIN (VALUES
    ('1', '입금', 850000::NUMERIC, '국민연금공단', 3, 320000::NUMERIC),
    ('2', '출금',  42300::NUMERIC, '전기요금',     5,  -530000::NUMERIC),
    ('3', '출금',  31500::NUMERIC, '○○마트',       9,  -487700::NUMERIC)
) tx(tx_no, tx_type, amount, counterparty, days_ago, balance_after);

INSERT INTO card
    (card_id, user_id, card_company, card_name, card_number_masked, payment_due_day, created_at)
SELECT 'cd_demo_' || suffix, u.user_id, 'KB국민카드', '굿데이 카드',
       '1234-**-****-' || last_four,
       LEAST(EXTRACT(DAY FROM (date_trunc('month', CURRENT_DATE) + INTERVAL '1 month - 1 day'))::INTEGER,
             EXTRACT(DAY FROM CURRENT_DATE)::INTEGER + 5),
       CURRENT_TIMESTAMP
FROM (VALUES
    ('01011110001', 'a', '1001'), ('01011110002', 'b', '1002'), ('01011110003', 'c', '1003')
) persona(phone_number, suffix, last_four)
JOIN "user" u USING (phone_number);

INSERT INTO card_transaction (card_tx_id, card_id, merchant_name, amount, approved_at)
SELECT 'ctx_demo_' || suffix, 'cd_demo_' || suffix, '○○마트', 32400,
       CURRENT_TIMESTAMP - INTERVAL '2 days'
FROM (VALUES ('a'), ('b'), ('c')) persona(suffix);

INSERT INTO insurance_policy
    (policy_id, user_id, insurer_name, product_name, premium_amount,
     payment_status, next_payment_date, created_at)
SELECT 'ip_demo_' || suffix, u.user_id, 'KB손해보험', '건강보험', 65000,
       '정상납입', CURRENT_DATE + 19, CURRENT_TIMESTAMP
FROM (VALUES
    ('01011110001', 'a'), ('01011110002', 'b'), ('01011110003', 'c')
) persona(phone_number, suffix)
JOIN "user" u USING (phone_number);

INSERT INTO favorite_recipient
    (favorite_id, user_id, alias, account_number, bank_name, holder_name, created_at)
SELECT 'fv_demo_daughter', user_id, '딸', '123456789012', '국민은행', '홍○○', CURRENT_TIMESTAMP
FROM "user"
WHERE phone_number = '01011110001';

-- ════════════════════════════════════════════════════════════════════════
-- 레인 C — 데모 장소 시드 (구 V306)
-- ════════════════════════════════════════════════════════════════════════

INSERT INTO address (address_id, address_text, lat, lng)
VALUES
    ('ad_demo_home',
     '경상북도 울진군 매화면 기양1리',
     36.9055133, 129.3727583),
    ('ad_demo_hospital',
     '경상북도 울진군 울진읍 울진중앙로 136, 울진농협 3층',
     36.9937250, 129.4015256);

UPDATE "user"
SET home_address_id = 'ad_demo_home'
WHERE phone_number = '01011110001';
