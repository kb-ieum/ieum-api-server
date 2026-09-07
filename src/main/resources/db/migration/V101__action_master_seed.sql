-- 레인 A. ACTION_MASTER 레지스트리 — 게이트 6 + 업무 단계 17 (닫힌 집합).
-- 시드 값 출처: docs/02-glossary-and-ids.md 2절, docs/07-constants.md 1절.
-- ⚠️ ACTION_MASTER 시드는 레인 A 소유(docs/backend/01-architecture.md 7절) — 테이블은
--   channel.master(레인 B)가 TASK_STEP.action_id로 읽기만 한다.
--
-- 🔲 label: 사용자 표시용 문구는 아직 확정 문구가 없어(노션 「10. 용어집」 확정 전) 이 시드가
--   임시로 붙인 값이다. docs/02-glossary-and-ids.md 7절의 금칙어(인증/이체·출금/승인·실행/
--   비대면·대면)는 피했다. 리허설 전 최종 문구로 교체한다.
-- 🔲 field_schema: 필수 필드의 key·type만 docs/02-glossary-and-ids.md 2절 + docs/07-constants.md
--   1절(난이도 계산표의 필드 타입)에서 직접 확인 가능한 것만 채웠다. 선택 필드(예: FIN-01~03의
--   ref, FIN-08~10의 topic·preferred_at)는 근거 문서에 정확한 key 이름이 없어 넣지 않았다 —
--   지어내지 않고 비워둔다. LLM 프롬프트 카탈로그를 만드는 이슈에서 채운다.
-- 🔲 default_duration_sec: TASK_STEP 전체는 07-constants.md 1절 표에 "—"로 남아 있다("부담은
--   필드에서 나온다"). 컬럼이 NOT NULL이라 0으로 채웠다 — difficulty_weight=0과 같은 규약.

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
-- difficulty_weight·default_duration_sec은 전부 0 — 부담은 필드에서 나온다(07-constants.md 1절).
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
        '[{"key":"title","type":"text","required":true},{"key":"date","type":"date","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, TRUE),
    ('LIFE_04_SCHEDULE_EDIT',    'TASK_STEP', '일정 수정',
        '[{"key":"schedule","type":"ref","required":true}]'::jsonb,
        0, 'envelope', 'Y', 0, TRUE);
