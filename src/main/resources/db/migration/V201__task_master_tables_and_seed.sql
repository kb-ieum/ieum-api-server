-- 레인 B. TASK_TYPE / TASK_STEP / TASK_STEP_GATE 마스터와 시드.
-- 값 출처: docs/06-domain-rules.md 2절, docs/07-constants.md 2절.
-- ACTION_MASTER는 레인 A의 V101이 소유하므로 여기서는 FK로 읽기만 한다.
-- channel_verdict는 저장 여부가 미확정(🔲)이라 컬럼으로 캐시하지 않는다.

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

-- 마스터 PK는 의미 있는 코드다. st_ 접두어 뒤에 업무 번호와 단계 순서를 붙인다.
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

