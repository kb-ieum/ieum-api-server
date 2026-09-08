# BE 03. 데이터베이스 스키마

> ⚠️ **ERD는 아직 "초안(미확정)" 항목을 남기고 있다.** "논의 필요"로 남아 있는 것은
> 8절에 따로 모았다. **구조를 바꾸기 전에 8절과 노션
> [「8. ERD」](https://app.notion.com/p/3d421aaa2bcb81678c47d41dcb6b58ef)를 먼저 읽는다.**

## 0. 영속 경계 — 무엇을 DB에 넣고 무엇을 넣지 않는가 ★

| 데이터 | 저장 위치 | 이유 |
|---|---|---|
| 오간 메시지 기록 | **관계형** (`CONVERSATION_*`) | 세션이 끝나도 남아야 한다 |
| 확인된 업무·단계 진행 | **관계형** (`TASK_*`) | 세션이 끊겨도 이어가야 한다 |
| **업무 대기열 (pending 큐)** | **인메모리** | 사용자가 하겠다고 한 적 없는 것은 아무것도 남기지 않는다 |
| **진행 중 필드 값** | **관계형** (`ACTION_PROGRESS.field_values`) | ★ 사용자가 진입 화면에서 분 단위로 머물러, 휘발되면 프리필이 날아간다 |
| **예약 초안** | **인메모리** (세션 객체) | 확정 전 휘발성. `RESERVATION`에 "초안" 상태를 두면 슬롯 카운터 의미가 흐려진다 |
| 마지막 시스템 질문 | **파생** | 그 세션의 가장 최근 assistant 메시지와 같다. 필요할 때 로그에서 파생 (캐싱은 별개 문제) |
| LLM 판단 호출 로그 | **애플리케이션 로그만** | 쿼리 가능한 비즈니스 엔티티가 아니라 판단 스냅샷 |
| 실시간 신호 카운트 | **인메모리** (세션 스코프) | 세션 종료 시 폐기. 프로필로 승격하지 않음 |
| STT 정규화 이력 | **애플리케이션 로그만** | 대화 기록을 오염시키지 않기 위해 |

★ **영속화 경계 = 큐 항목이 `in_progress`로 전환되는 순간** = 사용자가 "네"라고 한 순간.
`02-policy/consent-principle.md`의 실행 전 확인 원칙과 같은 선이다.

---

## 1. Flyway 규칙

| 레인 | 버전 대역 |
|---|---|
| A (`conversation`, `nlu`) | **`V1xx__*.sql`** |
| B (`channel`, `visit`, `schedule`) | **`V2xx__*.sql`** |
| C (`auth`, `finance`) | **`V3xx__*.sql`** |

같은 번호를 두 사람이 쓰는 사고가 원천 차단된다.
**시드도 마이그레이션에 포함한다** — `docker compose down -v` 후 다시 띄우면 데모가 그대로
복구돼야 한다. 손으로 스크립트를 돌리는 방식은 리허설 중에 반드시 사고가 난다.

---

## 2. 계정 · 인증 · 계좌 · 거래 (레인 C)

```
USER
  user_id                    PK  string
  phone_number                   string, UNIQUE
  name                           string, nullable     기존 사용자 호환; 신규 가입 API에서는 필수
  signup_at                      datetime
  representative_account_id  FK  → ACCOUNT, nullable
  home_address_id            FK  → ADDRESS, nullable      ★ VISIT-02의 거주지 기준

DEVICE
  device_id                  PK  string
  user_id                    FK
  registered_at                  datetime
  last_sensitive_auth_at         datetime, nullable  ★ 민감정보 게이트(5분)의 기준 시각
                                                     최초 인증 전 null

AUTH_CREDENTIAL
  credential_id              PK  string
  user_id                    FK
  device_id                  FK
  credential_type                'PIN' | 'BIOMETRIC'
  credential_key                 string    PIN 해시(BCrypt) 또는 생체 공개키
                                           Android Keystore 변경안: X.509 DER, padding 없는 Base64URL
  created_at                     datetime
  last_used_at                   datetime, nullable   최초 사용 전 null
  UNIQUE (device_id, credential_type)                기기당 PIN·BIOMETRIC 각 하나

AUTH_SESSION
  session_id                 PK  string
  user_id / device_id        FK
  access_token_hash              string, UNIQUE
  refresh_token_hash             string, UNIQUE
  issued_at                      datetime
  expires_at                     datetime  Refresh Token 만료 시각
  revoked_at                     datetime, nullable   ★ rotation 시 이전 것 무효화

ACCOUNT_CONSENT                              ★ 오픈뱅킹 단일 체계 (마이데이터 아님)
  consent_id                 PK  string
  user_id                    FK
  consent_type                   'inquiry' | 'transfer'
  consented_at                   datetime
  consent_expires_at             datetime   최장 1년, FR-S-AUTH-03 재동의 기준
  status                         'active' | 'expired' | 'revoked'

ACCOUNT
  account_id                 PK  string
  user_id                    FK              ★ CONSENT가 아니라 USER에 직접 종속
  last_synced_consent_id     FK  → ACCOUNT_CONSENT(inquiry), nullable
  bank_name / account_number_masked / account_type   string
  balance                        decimal
  is_representative              boolean
  created_at / updated_at        datetime

TRANSACTION                                   ★ v14에서 세 컬럼 추가
  transaction_id             PK  string
  account_id                 FK
  task_instance_id           FK  nullable   어느 업무로 발생한 거래인지 (시드 거래는 null)
  idempotency_key                string, nullable, ★ UNIQUE
                                           = TASK_STEP_PROGRESS.progress_id. 이중 송금 차단
  status                         'pending' | 'completed' | 'failed' | 'unknown'
                                           ★ 실행 전에 pending으로 먼저 insert
  transaction_type               '입금' | '출금' | '이체'
  amount                         decimal
  counterparty_name              string, nullable
  memo                           string, nullable
  transacted_at                  datetime
  balance_after                  decimal, nullable   ★ status=completed일 때만

ADDRESS                                       ★ PLACE와 별개 엔티티다 (혼동 주의)
  address_id                 PK  string
  address_text                   string
  lat / lng                      float, nullable   해커톤: 하드코딩

AUTOTRANSFER_RULE                             ★ 지속되는 규칙이라 TRANSACTION으로 못 담음
  rule_id                    PK  string
  user_id                    FK
  target_org                     string   자유 문자열 (ORGANIZATION 마스터와 무관)
  amount                         decimal
  cycle                          string
  status                         'active' | 'cancelled'
  created_at                     datetime

FAVORITE_RECIPIENT
  favorite_id                PK  string
  user_id                    FK
  alias                          string   예: "딸"
  account_number / bank_name     string
  holder_name                    string   ★ 등록 시 계좌실명조회로 확인한 예금주
  created_at                     datetime

CARD                                          ★ 읽기 전용
  card_id                    PK  string
  user_id                    FK
  card_company / card_name / card_number_masked   string
  payment_due_day                int      ★ FR-S-LIFE-01의 "카드값 결제일" 자동 감지 입력
  created_at                     datetime

CARD_TRANSACTION                              ★ 읽기 전용
  card_tx_id                 PK  string
  card_id                    FK
  merchant_name                  string
  amount                         decimal
  approved_at                    datetime

INSURANCE_POLICY                              ★ 읽기 전용
  policy_id                  PK  string
  user_id                    FK
  insurer_name / product_name    string
  premium_amount                 decimal
  payment_status                 '정상납입' | '연체' | '납입완료'
  next_payment_date              date     ★ "보험료 납부일" 자동 감지 입력
  created_at                     datetime
```

**"이번 달 카드 이용금액"은 컬럼으로 두지 않는다** — `CARD_TRANSACTION` 집계로 파생시킨다.
저장하면 갱신 주체와 시점이 또 문제가 된다.

⚠️ **`CARD`/`INSURANCE_POLICY`에는 `ACCOUNT_CONSENT` FK를 두지 않는다** — 카드·보험은
오픈뱅킹 범위 밖이라 연결할 동의 row 자체가 없다.

---

## 3. FAFDS — 업무 마스터 + 진행 상태 (레인 B)

```
TASK_TYPE                                     ★ FIN과 LIFE 전 도메인을 덮는다
  task_type_id               PK  string   예: 'FR-S-FIN-04'
  domain                         'FIN' | 'LIFE'
  bank_name                      string, nullable   FIN만. 해커톤: 국민은행 고정
  name                           string

TASK_STEP
  step_id                    PK  string
  task_type_id               FK
  step_order                     int
  name                           string
  precondition_step_id       FK  → TASK_STEP (self), nullable
  action_id                  FK  string   → ACTION_MASTER  ★ NOT NULL (모든 단계가 action을 갖는다)
  physical_delivery_method       '불필요' | '우편가능' | '본인직접수령필수'
  document_signature_requirement '불필요' | '비대면대체가능' | '실물서명필수'
  expected_duration_min          int      docs/07-constants.md 2절
  channel_verdict                '비대면' | '대면'   ★ 규칙으로 자동 도출한 캐시값

ACTION_MASTER                                 ★ 게이트와 업무 단계가 한 레지스트리에
  action_id                  PK  string   GATE:      SELF_AUTH / PHONE_VERIFY /
                                                     PLACE_SEARCH / CERT_AUTH /
                                                     VIDEO_CALL / E_SIGNATURE
                                          TASK_STEP: FIN_04_TRANSFER / FIN_05_BILLPAY /
                                                     FIN_06_AUTOPAY / ... / LIFE_04_SCHEDULE_EDIT
  family                         string   'GATE' | 'TASK_STEP'  ★ 서버 내부. 와이어에 안 나감
  label                          string   사용자 표시용
  field_schema                   JSONB    [{key, label, type, required, persist}]
  difficulty_weight              int      게이트 자체 난이도. TASK_STEP은 0 (필드에서 나옴)
  failure_mode                   string   'sync_4xx' | 'envelope'
  feasible                       string   Y/N
  default_duration_min           int
  → ★ INFO_INPUT / ADDRESS 행은 없다. 그것들은 action이 아니라 필드 타입이었다
  → ★ family='TASK_STEP' 행이 LLM 프롬프트의 action 카탈로그를 생성한다
    (04-conversation-pipeline.md 3-2절). 손으로 두 벌 관리하지 않는다 —
    레지스트리 한 곳이 프롬프트 · 런타임 필드 스키마 · FE 화면 필드를 전부 먹인다
  → ⚠️ domain 컬럼을 두지 않는다. TASK_TYPE.domain에 이미 있고 카탈로그는 조인으로 얻는다

TASK_STEP_GATE                                조인 테이블. PK = (step_id, action_id) 복합
  step_id                    FK
  action_id                  FK  → ACTION_MASTER (family='GATE')
  → 이 단계가 요구하는 게이트 목록. 값 채우기는 TASK_STEP.action_id가 담당한다

TASK_INSTANCE                                 ★ 사용자 확인 후에만 생성
  instance_id                PK  string
  user_id / task_type_id     FK
  session_id                 FK  → CONVERSATION_SESSION, nullable
  status                         'in_progress' | 'completed' | 'failed' | 'abandoned'
  created_at                     datetime   in_progress 전환 시각
  completed_at                   datetime, nullable
  current_step_id            FK  nullable

TASK_STEP_PROGRESS
  progress_id                PK  string   ★ 그대로 멱등성 키로 쓰인다
  instance_id / step_id      FK
  status                         'pending' | 'completed' | 'failed'
  slot_values                    JSONB, nullable   ★ v17 신설
      { "<slot_key>": { "value": <원값|null>, "display": <문자열|null>,
                        "filled_via": "voice"|"touch"|"text"|null,
                        "filled_at": <datetime|null> } }
  completed_at                   datetime, nullable
  → ★ 인스턴스 생성 시 전 단계를 미리 pending으로 만든다 (도달 시 만들면
     S-RESERVATION-LIST의 "예약 미정"을 조회할 수 없다)
  → ★ 그때 slot_values도 함께 만든다 — slot_schema_key의 전 슬롯을 넣고, 발화에서
     파싱된 값은 채우고(프리필) 나머지는 value:null. 골격이 항상 완전해야
     GET /actions/{id} 하나로 앱이 화면을 그릴 수 있다 (field_schema를 앱에 복제하지 않음)

ACTION_PROGRESS                               ★ 페이로드 저장소이자 호출 기록
  action_progress_id         PK  string   ★ 와이어에 나가는 유일한 진행 식별자
  step_progress_id           FK
  action_id                  FK  → ACTION_MASTER
  status                         'pending' | 'completed' | 'failed'
  field_values                   JSONB   { key: {value, display, filled_via, filled_at} }
                                         ★ field_schema[].persist=false인 필드는 저장 안 함
  result                         'success' | 'fail' | null
  created_at / completed_at      datetime
  → 필드 값의 저장소는 여기 한 곳뿐이다
```

### 3-1. `ACTION_MASTER.field_schema` 실값

```
SELF_AUTH:      { method: "PIN"|"BIOMETRIC", result: "success"|"fail" }
PHONE_VERIFY:   { phone_number: string, otp_sent_at: datetime, otp_verified_at: datetime|null }
INFO_INPUT:     { slot_name: string, slot_value: string|number|date,
                  filled_via: "voice"|"touch"|"text" }
PLACE_SEARCH:   { query_category: string,
                  candidates: [{org_id, name, distance_m}], selected_org_id: string }
ADDRESS:        { raw_utterance: string, resolved_address_text: string,
                  lat: number, lng: number }

CERT_AUTH / VIDEO_CALL / E_SIGNATURE:  🔲 보류 (해커톤에서 호출되지 않음)
```

★ **이 스키마가 곧 인터페이스 신호 프로토콜의 요청/응답 스키마다.**
`ACTION_PROGRESS.field_values`에 그대로 들어가므로 **별도 감사 로깅 스키마가 필요 없다.**

---

## 4. 기관 · 장소 · 예약 슬롯 · 방문 예약 (레인 B)

```
PLACE                                         ★ ORGANIZATION 전용 (ADDRESS와 별개)
  place_id                   PK  string
  name                           string, nullable
  address                        string
  lat / lng                      float

ORGANIZATION
  org_id                     PK  string
  org_type                       해커톤: 'bank_branch' 고정
  name                           string
  place_id                   FK

ORG_WEEKLY_SCHEDULE                           주간 반복 템플릿
  schedule_id                PK  string
  org_id                     FK
  day_of_week                    int (0~6)
  start_time / end_time          time
  assigned_staff_count           int
  slot_unit_minutes              int   = 30
  capacity_per_slot              int   = 2

ORG_SLOT                                      ★ 배치가 템플릿에서 4주치 미리 생성
  slot_id                    PK  string
  org_id                     FK
  schedule_id                FK  nullable (수기 예외 슬롯이면 null)
  slot_date                      date
  start_time / end_time          time
  capacity                       int
  available_count                int   ★ 예약 확정 −1 / 취소 +1. 여기만 움직인다
                                         (예약 하나가 슬롯 N칸을 쓰면 그 N칸이
                                         한 트랜잭션에서 함께 움직인다 — 4-1절)

RESERVATION                                   ★ FR-S-VISIT-04에서만 생성
  reservation_id             PK  string
  user_id                    FK
  step_progress_id           FK  → TASK_STEP_PROGRESS
                                 ★ 예약은 업무 전체가 아니라 대면 '단계' 하나에 붙는다
  business_type                  string   FR-S-FIN-07~10 중 어느 업무인지
  status                         'reserved' | 'cancelled' | 'completed'
                                 ★ 초안 상태는 없다 (초안은 세션 객체에만)
  reserved_at                    datetime  이때 ORG_SLOT.available_count −1
  visit_datetime                 datetime  ★ 점유 슬롯 중 slot_order=0의 시작 시각
  optimized_yn                   boolean   VISIT-03 제안을 거쳤는지
  optimization_reason            string, nullable   optimized_yn=true일 때만
  companion_yn                   boolean            (스트레치)
  companion_contact              string, nullable   (스트레치)
  guardian_id                FK  nullable           (스트레치)
  context_summary                string, nullable   AI 요약 또는 사용자 메모
  organization_notes             string, nullable   🔲 8절 참고
  ※ slot_id 컬럼을 두지 않는다 — 아래 RESERVATION_SLOT이 담당한다 (45분 대출 상담처럼
    슬롯을 2칸 이상 쓰는 예약을 표현하기 위함)

RESERVATION_SLOT                              ★ 예약이 점유하는 슬롯 각각
  reservation_id             PK,FK → RESERVATION
  slot_id                    PK,FK → ORG_SLOT
  slot_order                     int   0부터. 예약 안에서 슬롯 순서 — 연속성 검증·
                                       종료시각 계산용 (RESERVATION.slot_id가 하던 역할 대체)
```

### 4-1. ★ 슬롯 카운터가 움직이는 지점은 두 곳뿐 (단위는 N칸)

```
FR-C-VISIT-02  초안 생성  → 세션 객체         차감 없음
FR-S-VISIT-03  초안 갱신  → 세션 객체 갱신     차감 없음
FR-S-VISIT-04  신청 확정  → RESERVATION + RESERVATION_SLOT×N insert
                            + N칸 available_count −1 (한 트랜잭션)   ← 유일한 차감
FR-S-FIN-13    취소       → status=cancelled
                            + 그 예약의 RESERVATION_SLOT 전부 available_count +1
```

N(업무별 필요 슬롯 칸 수)은 `docs/07-constants.md` 2절 표가 출처다. **동시성 처리도
확정 지점 한 곳만 보면 된다**는 것은 그대로지만, 그 지점에서 N칸 중 일부만 차감되고
나머지가 실패하는 **부분 성공을 허용하지 않는다** — `UPDATE ... WHERE available_count > 0`
으로 N칸을 한 번에 갱신하고 영향받은 행 수가 N과 다르면 트랜잭션을 롤백한다. 신청 순간
N칸을 다 채울 수 없으면(만석이거나, 애초에 연속 슬롯이 부족하면) `409 SLOT_UNAVAILABLE`.
구체적인 확보·검증 절차와 연속 슬롯(점심시간·영업종료 제외) 판단 기준은
`docs/backend/07-channel-visit-schedule.md` 5-4·6-3절.

---

## 5. 생활 일정 · 개인화 · 보호자(스트레치) (레인 B)

```
LIFE_SCHEDULE
  schedule_id                PK  string
  user_id                    FK
  category                       자동감지: 연금/카드값/공과금/예적금만기/대출상환/보험료
                                 수동: 생일/병원/경조사 등
  title                          string
  event_datetime                 datetime   ★ 시각은 null일 수 있다
  source                         'auto' | 'manual'   ★ 수정하면 manual로 바뀐다
  account_id                 FK  nullable (자동감지분만)
  address_id                 FK  → ADDRESS, nullable   ★ VISIT-03의 입력

SCHEDULE_NOTIFICATION
  notification_id            PK  string
  schedule_id                FK
  sent_at                        datetime   ★ 중복 발송 방지용

PERSONALIZATION_PROFILE                       ★ CHN-02 정적 프로필. 해커톤: 시드 하드코딩
  user_id                    PK
  signup_date                    date
  total_sessions                 int
  total_completed_tasks          int
  recent_30d_frequency           int

TASK_TYPE_SUCCESS_RATE
  user_id / task_type_id     FK
  success_rate                   float
  → ★ 분모에 completed와 failed만. abandoned는 제외

GUARDIAN / GUARDIAN_NOTIFICATION_LOG / GUARDIAN_INTERVENTION_LOG   (스트레치)
  → 테이블은 만들되 화면·API는 만들지 않는다.
     GUARDIAN_INTERVENTION_LOG는 데이터가 쌓일 경로가 없어 CHN-02에서 항상 만점 10 고정
```

---

## 6. 대화 이력 (레인 A)

```
CONVERSATION_SESSION
  session_id                 PK  string   ★ 인메모리 세션 객체와 같은 값을 공유한다
  user_id                    FK
  started_at                     datetime
  ended_at                       datetime, nullable
  status                         'active' | 'ended'

CONVERSATION_MESSAGE                          한 행 = 한 사람의 발화/응답 하나
  message_id                 PK  string
  session_id                 FK
  turn_seq                       int      사용자-AI 한 쌍
  sender                         'user' | 'assistant'
  content                        string   ★ 텍스트 전용 (오디오 저장 안 함).
                                          assistant가 processing이면 null
  status                         'processing' | 'ready' | 'failed'   ← assistant 전용
  requested_at                   datetime
  completed_at                   datetime, nullable
  parsed_input                   JSONB, nullable   ← user 전용. 진행 중 슬롯 값
  signals                        JSONB, nullable   ← user 전용. 혼란표현 등 태그
  trigger                        string            ← assistant 전용
                                 'utterance' (기본) | 'help_request'
                                 ★ 도움 요청은 assistant row만 남긴다. user row를 만들면
                                   사용자가 하지 않은 말이 이력에 적힌다
                                 ★ turn_seq는 직전 턴과 같다 — 새 턴이 아니라 그 턴 안에서 막힌 것
  next_interface                 JSONB, nullable   ← assistant 전용
                                 { interface_id, task_instance_id, step_id, params }
  interface_outcome              JSONB, nullable   ← assistant 전용
                                 { result, attempt_count, completed_at, last_call_id }
  task_instance_id           FK  nullable   어느 업무 맥락에서 오간 말인지
  step_id                    FK  nullable
```

### 6-1. ★ 이 테이블은 **실제 발화·응답만** 담는다

PIN 입력 결과 같은 인터페이스 제출은 **새 메시지 row로 만들지 않는다**:
- PIN 입력 결과는 **발화가 아니다.** `content`에 무엇을 넣어도 대화 재생 시 어색해진다.
- `ACTION_PROGRESS`가 이미 그 기록을 담당한다 — 이중 기록.

대신 **신호를 보낸 그 assistant 메시지에 결과를 사후 기록**한다:
`next_interface`(무엇을 요구했나)와 `interface_outcome`(어떻게 끝났나)이 한 row에서 짝을
이룬다. `attempt_count` 덕분에 대화를 재생하면 **"여기서 세 번 틀리고 통과했다"까지 읽힌다.**

### 6-2. `status`는 비동기 폴링용
`request_id` → 이 row를 찾아 `status`/`content`/`next_interface`를 반환한다.
(세션 객체에 `current_turn`을 내장하는 안은 **철회됐다.**)

---

## 7. 인메모리 세션 객체 스키마 (관계형 아님, 레인 A 소유)

`ConcurrentHashMap<sessionId, Session>` + 유휴 TTL 30분.

```json
{
  "session_id": "cs_...",
  "user_id": "us_...",
  "status": "active | ended",
  "started_at": "datetime",
  "idle_timeout_minutes": 30,

  "task_queue": [
    { "queue_item_id": "세션 로컬 식별자",
      "task_type_id": "FR-S-FIN-04",
      "status": "pending | in_progress",
      "slots": { "수취인": "딸", "금액": 50000 },
      "confidence": 0.92,
      "created_at": "datetime",
      "mention_order": 1,
      "task_instance_id": "ti_... | null",
      "action_progress_id": "ap_... | null" }
  ],
  "in_progress_queue_item_id": "string | null",

  "last_system_question": {
    "target_instance_id": "...",
    "question_type": "confirm | slot_request | vague_clarify",
    "expected_answer_shape": "yes_no | slot_value | free_text",
    "question_text_or_intent_summary": "..."
  },

  "reservation_draft": {
    "task_instance_id": "...", "step_progress_id": "...",
    "org_id": "...", "slot_id": "...", "visit_datetime": "...",
    "source": "auto_nearest | visit03_optimized | user_selected",
    "optimization_reason": "string | null",
    "time_estimated": true,
    "created_at": "..."
  },

  "realtime_signals": { "retry_count": 0, "confusion_count": 0, "help_count": 0 }
  // ↑ ERD 문서에서 `REALTIME_SIGNAL_LOG`로 부르는 구조. 세션 스코프라 관계형 테이블이
  //   아니고, 세션 종료 시 폐기되며 정적 프로필로 승격하지 않는다
}
```

⚠️ **세션 객체가 인메모리이므로 앱 인스턴스는 1개로 고정한다.**
스케일아웃하려면 Redis로 빼야 한다 — 실 서비스 과제.

⚠️ **세션이 끊기면 진행 중이던 부분 슬롯이 사라진다.** 인스턴스는 `in_progress`로 남지만
재개하면 슬롯을 다시 물어야 한다. 해커톤 범위에서는 문제되지 않는다.

---

## 8. 🔲 ERD 원본이 "논의 필요"로 남긴 것

**바꾸기 전에 원본([노션 「8. ERD」](https://app.notion.com/p/3d421aaa2bcb81678c47d41dcb6b58ef))의 해당 논의 항목을 읽는다.**

| 항목 | 내용 |
|---|---|
| `TASK_STEP.channel_verdict` | 파생 필드를 컬럼에 캐시할지 매번 계산할지. 저장하면 마스터 변경 시 재계산/무효화 로직 필요 |

| `RESERVATION.organization_notes` | **값을 넣을 주체(기관 담당자)가 시스템상 존재하지 않는다.** 해커톤은 시드로 채우면 되지만 실 서비스는 최소한의 입력 경로가 필요 |
| `companion_contact` + `guardian_id` | 보호자 기능이 스트레치라 이 조합이 과할 수 있음 |
| `context_summary` | "AI 요약"과 "사용자 메모" 두 출처가 한 컬럼. 구분 필요하면 `context_source` 추가 |
| `ORGANIZATION.place_id` 카디널리티 | 1:1로 뒀으나 한 place에 여러 조직이 가능할 수도. 해커톤 범위에선 차이 없음 |
| `ACCOUNT.last_synced_consent_id` | 매 갱신마다 overwrite할지, 별도 `ACCOUNT_SYNC_LOG`로 쌓을지. 지금은 단일 FK(최근 값만) |
| `CONVERSATION_MESSAGE` 컬럼 혼재 | 발신자에 따라서만 의미 있는 컬럼이 섞여 있음. 늘어나면 발신자별 하위 테이블로 쪼갤 수 있음 |
| `signals`(영속) vs 인메모리 신호 | 개인화 점수는 **`CONVERSATION_MESSAGE.signals`를 읽지 않는다**는 전제. 둘 다 유지할지 합칠지 미확정 |
| 감사 로그 · 데이터 보관 기간 | 관련 NFR이 없어 판단 근거가 없다 — 만들지 않는다 |
