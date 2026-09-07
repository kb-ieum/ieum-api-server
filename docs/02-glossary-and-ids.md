# 02. 용어 · ID 체계 · enum 값

> **이름을 지어내지 않기 위한 문서다.** 새 이름이 필요하면 여기부터 확인한다.

## 1. ID 표기 규약

| 표기 | 뜻 | 예 |
|---|---|---|
| `FR-<액터>-<도메인>-<번호>` | 기능 요구사항. 액터: `C`(공통)/`S`(시니어) | `FR-S-FIN-04` |
| `NFR-<도메인>-<번호>` | 비기능. 도메인: `ACC`/`PERF` (**`SEC` 없음**) | `NFR-ACC-01` |
| `S-<이름>` | 화면 ID — ★ **FE 내부 표기다. API 계약에는 나오지 않는다** | `S-EXEC-CONFIRM` |
| `action_id` | `next{kind:"action"}`의 `id`. 업무 단계와 게이트가 같은 네임스페이스 | `FIN_04_TRANSFER` · `SELF_AUTH` |
| 필드 키 | **영문 스네이크.** 카탈로그는 `docs/06-domain-rules.md` 2-1절 | `recipient` · `amount` |
| 필드 타입 | 소문자. `ACTION_MASTER.field_schema[].type` | `money` · `ref` · `place` |
| 🔲 | **아직 안 정해진 것.** 임의로 채우지 말 것 | |

FR 도메인: `AUTH` / `CONV` / `CHN` / `FIN` / `LIFE` / `GRD` / `VISIT`

**상태값은 전부 영문 스네이크로 쓴다.** 문서에서 한글은 괄호 병기일 뿐, 코드/DB/API에는
영문만 들어간다.

---

## 2. `ACTION_MASTER` 레지스트리 — 게이트 6 + 업무 단계 17 (닫힌 집합)

**업무 단계와 게이트가 같은 네임스페이스(`action_id`)를 쓴다.** 클라이언트 입장에서
`SELF_AUTH`(PIN 넣고 제출)와 `FIN_04_TRANSFER`(수취인·금액 넣고 제출)는 같은 동작이라
나눌 근거가 없다. 나누는 것은 서버 내부 분류(`ACTION_MASTER.family`)뿐이고 **와이어에는
나가지 않는다.**

### 2-1. 게이트 action 6종 (`family = 'GATE'`)

| `action_id` | 하는 일 | 해커톤 충족가능(`feasible`) | 난이도(`difficulty_weight`) | 기본소요(`default_duration_sec`) | `failure_mode` |
|---|---|---|---:|---:|---|
| `SELF_AUTH` | 계정 소유자 본인 확인 (PIN 또는 생체) | Y | 2 | 15 | `sync_4xx` |
| `PHONE_VERIFY` | 특정 전화번호 소유를 SMS로 확인. **제3자 번호에도 쓰임** | Y | 5 | 60 | `sync_4xx` |
| `PLACE_SEARCH` | 공유 카테고리(은행 지점) 안에서 후보를 검색해 **고르는** 것 | Y | **0** (난이도는 `choice` 필드 쪽 3) | 45 | `envelope` |
| `CERT_AUTH` | 공동/금융인증서·ARS 외부 신원확인 | **N** → `PHONE_VERIFY`로 대체 | 8 | 120 | — |
| `VIDEO_CALL` | 화상통화 신원확인 | N (미구현) | 9 | 180 | — |
| `E_SIGNATURE` | 터치 전자서명 | N (미구현) | 7 | 40 | — |

`VIDEO_CALL`·`E_SIGNATURE`는 **row만 있고 와이어에 나가지 않는다** — 이들을 요구하는 단계는
`feasible='N'`이라 CHN-01에서 대면으로 판정되기 때문이다.

### 2-2. 업무 단계 action 17종 (`family = 'TASK_STEP'`)

**모든 업무 단계는 action row를 갖는다** (`TASK_STEP.action_id`는 NOT NULL). 필수 필드가
0개면 진입 화면 없이 곧바로 게이트/실행으로 가고, `feasible='N'`이면 클라이언트에
내려보내지 않고 서버가 예약 초안 생성(`FR-C-VISIT-02`)으로 간다.

| `action_id` | 업무 / 단계 | 필수 필드 | 게이트 | `feasible` | `failure_mode` |
|---|---|---|---|---|---|
| `FIN_01_INQUIRY_ACCOUNT` | `FR-S-FIN-01` 계좌 조회 | (없음 — `ref` 선택) | `SELF_AUTH` | Y | `envelope` |
| `FIN_02_INQUIRY_CARD` | `FR-S-FIN-02` 카드 조회 | (없음 — `ref` 선택) | `SELF_AUTH` | Y | `envelope` |
| `FIN_03_INQUIRY_INSURANCE` | `FR-S-FIN-03` 보험 조회 | (없음) | `SELF_AUTH` | Y | `envelope` |
| `FIN_04_TRANSFER` | `FR-S-FIN-04` 송금 | `recipient` `amount` | `SELF_AUTH` | Y | `envelope` |
| `FIN_05_BILLPAY` | `FR-S-FIN-05` 공과금 납부 | `payee` `amount` | `SELF_AUTH` | Y | `envelope` |
| `FIN_06_AUTOPAY` | `FR-S-FIN-06` 자동이체 | `payee` `amount` `cycle` | `SELF_AUTH` | Y | `envelope` |
| `FIN_07_REISSUE_APPLY` | `FR-S-FIN-07` 통장 재발급 **단계1(신청)** | (없음) | `SELF_AUTH` | Y | `envelope` |
| `FIN_07_REISSUE_PICKUP` | `FR-S-FIN-07` **단계2(실물 수령)** | (없음) | 없음 | **N** | — |
| `FIN_08_CONSULT_PRODUCT` | `FR-S-FIN-08` 상품 상담 | (없음 — `topic`·`preferred_at` 선택) | 없음 | **N** | — |
| `FIN_09_CONSULT_LOAN` | `FR-S-FIN-09` 대출 상담 | 위와 같음 | 없음 | **N** | — |
| `FIN_10_CONSULT_GENERAL` | `FR-S-FIN-10` 기타 창구 상담 | 위와 같음 | 없음 | **N** | — |
| `FIN_11_FAVORITE` | `FR-S-FIN-11` 즐겨찾는 수취인 등록 | `alias` `account_number` | 없음 | Y | `envelope` |
| `FIN_12_MAIN_ACCOUNT` | `FR-S-FIN-12` 대표 계좌 변경 | `account` | 없음 | Y | `envelope` |
| `FIN_13_CANCEL_RESERVATION` | `FR-S-FIN-13` 대면 업무 예약 취소 | `reservation` | 없음 | Y | `envelope` |
| `FIN_14_GUIDE` | `FR-S-FIN-14` 금융 업무 안내 | (없음 — `topic` 선택) | 없음 | Y | `envelope` |
| `LIFE_01_SCHEDULE` | `FR-S-LIFE-01` 생활 일정 등록 | `title` `date` (`time`·`place` 선택) | 없음 | Y | `envelope` |
| `LIFE_04_SCHEDULE_EDIT` | `FR-S-LIFE-04` 생활 일정 수정/삭제 | `schedule` | 없음 | Y | `envelope` |

**진입 action은 16개**(업무유형 16종 각 1개)이고 여기에 `FIN_07_REISSUE_PICKUP`(2단계)이
더해져 **17행**이다.

🔲 `FIN_08_CONSULT_PRODUCT`·`FIN_10_CONSULT_GENERAL`의 이름이 업무 마스터 표의 업무명
(`예금만기·상속신탁 상담 예약` / `신규 보험 가입 상담 예약`)과 정확히 맞지 않는다.
**Day 0에 이름을 확정하고 시드·contract enum·프롬프트 카탈로그를 한 번에 맞춘다.**

### 2-3. 필드 타입 — 값의 성격 (화면을 지시하는 것이 아니다)

값을 채우는 부담은 action이 아니라 **필드 타입**이 갖는다. 난이도 실값은
`docs/07-constants.md` 1절.

| `type` | 값 | 난이도 |
|---|---|---:|
| `text` `ref` `money` `date` `time` `datetime` `enum` `account_no` | 값 하나 | 1 |
| `place` | 문자열 + 좌표. 사람마다 다른 단일 위치("우리집", 개인 일정 병원)를 **그대로 받는** 것 | 2 |
| `choice` | 후보 목록에서 **고르는** 것 (서버가 후보를 만들어 내려보낸다) | 3 |
| `secret` | PIN·OTP. ★ **저장되지 않는다** (`persist: false`) | — |

**⚠️ `place`와 `choice`를 혼동하지 말 것**:
- 여러 사람이 같은 카테고리로 인식하는 장소 중에서 **고르는** 것 → `choice` (`PLACE_SEARCH` action이 후보를 만든다)
- 사람마다 다른 곳을 가리키는 위치를 **그대로 받는** 것 → `place`

---

## 3. 화면 ID 21개

| ID | 이름 | 라우트 | 레인 |
|---|---|---|---|
| `S-LOGIN` | 로그인 | `/login` | F2 |
| `S-SMS-VERIFY` | SMS 인증 (가입·로그인·계좌연동 공용) | `/sms-verify` | F2 |
| `S-PIN-SETUP` | PIN(및 생체) 등록 | `/pin-setup` | F2 |
| `S-HOME-SENIOR` | 홈 | `/` | F2 |
| `S-ACCOUNT-LINK-INTRO` | 계좌 연동 시작 안내 | `/account/link-intro` | F2 |
| `S-ACCOUNT-LIST` | 연동 가능 계좌 선택 | `/account/list` | F2 |
| `S-REAUTH-NOTICE` | 출금동의 재동의 안내 | `/account/reauth` | F2 |
| `S-SENSITIVE-REAUTH` | 민감정보 재인증 (다이얼로그) | — | **F1** |
| `S-SETTINGS` | 설정 | `/settings` | F2 |
| `S-LOGOUT-CONFIRM` | 로그아웃 확인 (다이얼로그) | — | F2 |
| `S-INQUIRY-RESULT` | 조회 결과 (계좌/카드/보험 공용) | `/inquiry` | F2 |
| `S-FAVORITE-MANAGE` | 즐겨찾는 수취인 관리 | `/settings/favorites` | F2 |
| `S-EXEC-CONFIRM` | 실행 전 확인 | `/talk/confirm` | **F1** |
| `S-VISIT-PACKAGE` | 방문 패키지 안내 | `/visit-package` | F2 |
| `S-RESERVATION-DETAIL` | 예약 확인·수정·신청 | `/reservations/draft` | F2 |
| `S-BRANCH-SELECT` | 지점 선택 | `/reservations/draft/branch` | F2 |
| `S-SLOT-SELECT` | 방문 시각 선택 | `/reservations/draft/slot` | F2 |
| `S-RESERVATION-LIST` | 예약 목록 | `/reservations` | F2 |
| `S-SCHEDULE-LIST` | 생활 일정 목록 | `/schedules` | F2 |
| `S-SCHEDULE-DETAIL` | 일정 상세·수정·삭제 | `/schedules/:id` | F2 |
| `S-CHANNEL-SWITCH-SUGGEST` | 대면 전환 제안 | `/talk/switch` | **F1** |

추가로 라우트만 있는 **대화 화면** `/talk` (F1). 화면 ID가 아니라 앱 셸이다.

---

## 4. enum 값 — 전부 여기 있다

### 업무·단계 상태

| enum | 값 | 정의처 |
|---|---|---|
| `TASK_INSTANCE.status` | `in_progress` · `completed` · `failed` · `abandoned` | `docs/backend/03-database.md` 3절 |
| `TASK_STEP_PROGRESS.status` | `pending` · `completed` · `failed` | `docs/backend/03-database.md` 3절 |
| `ACTION_PROGRESS.status` | `pending` · `completed` · `failed` | `docs/backend/03-database.md` 3절 |
| 큐 항목 상태 (인메모리) | `pending` · `in_progress` (끝나면 큐에서 **제거**) | `docs/backend/03-database.md` 7절 |
| `channel_verdict` (단계) | `비대면` · `대면` → 코드에서는 `REMOTE` / `IN_PERSON` 권장 | CHN-01 |
| 업무 전체 채널 판정 | `완전비대면` · `혼합형` · `완전대면` | CHN-01 |

> **성공률 계산 규칙**: 분모에 `completed`와 `failed`만 넣고 **`abandoned`는 제외**한다.
> 시스템이 막은 것과 사용자가 그만둔 것을 같이 세면 안 되기 때문.

### 금융·예약

| enum | 값 |
|---|---|
| `TRANSACTION.status` | `pending` · `completed` · `failed` · `unknown` |
| `TRANSACTION.transaction_type` | `입금` · `출금` · `이체` |
| `ACCOUNT_CONSENT.consent_type` | `inquiry` (계좌 등록=조회 권한) · `transfer` (출금이체 동의) |
| `ACCOUNT_CONSENT.status` | `active` · `expired` · `revoked` |
| `RESERVATION.status` | `reserved` · `cancelled` · `completed` — **초안 상태는 없다** |
| `AUTOTRANSFER_RULE.status` | `active` · `cancelled` |
| `reservation_draft.source` | `auto_nearest` · `visit03_optimized` · `user_selected` |
| `INSURANCE_POLICY.payment_status` | `정상납입` · `연체` · `납입완료` |
| `TASK_STEP.physical_delivery_method` | `불필요` · `우편가능` · `본인직접수령필수` |
| `TASK_STEP.document_signature_requirement` | `불필요` · `비대면대체가능` · `실물서명필수` |

### 대화·인증

| enum | 값 |
|---|---|
| `CONVERSATION_SESSION.status` | `active` · `ended` |
| `CONVERSATION_MESSAGE.sender` | `user` · `assistant` (`system`은 아직 없음) |
| `CONVERSATION_MESSAGE.status` | `processing` · `ready` · `failed` (assistant 전용) |
| 폴링 응답 `status` | `processing` · `ready` · `failed` |
| `AUTH_CREDENTIAL.credential_type` | `PIN` · `BIOMETRIC` |
| SMS `purpose` | `signup` · `login` · `account_link` |
| LLM `safety_category` | `normal` · `out_of_scope` · `crisis` |
| `ACTION_PROGRESS.result` | `success` · `fail` |
| `LIFE_SCHEDULE.source` | `auto` · `manual` |
| `stt_meta.input_method` | `voice` · `text` |
| `field.filled_via` | `voice` · `touch` · `text` · `null` |
| `ACTION_MASTER.family` | `GATE` · `TASK_STEP` (서버 내부 — 와이어에 안 나감) |
| `ACTION_MASTER.failure_mode` | `sync_4xx` · `envelope` |
| `ACTION_MASTER.feasible` | `Y` · `N` (`N`이면 대면 판정 + 클라이언트에 안 내려감) |
| `ACTION_MASTER.voice_confirm` | `true` · `false` (기본 `false`) — `true`인 action의 진입 화면에서만 마이크가 열린다 |
| `next.data.voice_confirm` | `true` · `false` — 위 컬럼을 그대로 실어 보낸다 |
| `next.kind="state"`의 `id` | `INQUIRY_COMPLETED` · `REAUTH_REQUIRED` · `CHANNEL_SWITCH_SUGGESTED` · `VISIT_REQUIRED` · `RESERVATION_DRAFT_READY` |
| `next.kind` | `action` · `state` |
| `distance_origin` | `device` · `home` |
| FCM `type` | `schedule_reminder` · `transfer_resolved` |

### 에러 코드 (HTTP)
`VALIDATION_ERROR` · `FIELDS_INCOMPLETE` · `TOKEN_EXPIRED` · `SESSION_EXPIRED` ·
`REAUTH_REQUIRED` · `DEVICE_NOT_REGISTERED` · `AUTH_FAILED` · `CONSENT_REQUIRED` ·
`NOT_FOUND` · `SLOT_UNAVAILABLE` · `ACTION_ALREADY_COMPLETED` ·
`RESERVATION_ALREADY_CANCELLED` · `FAVORITE_ALIAS_DUPLICATE` · `UPSTREAM_ERROR` ·
`UPSTREAM_TIMEOUT` · `INTERNAL_ERROR` — 상세는 `docs/03-api-contract.md` 6절.

### 2-4. ★ `voice_confirm` — 마이크가 열리는 유일한 업무 화면

`ACTION_MASTER.voice_confirm` (boolean, 기본 `false`)이 **"응으로 제출"이 되는 action**을
레지스트리 값으로 정의한다. `kActionRoutes`나 클라이언트 코드에 하드코딩하지 않는다 —
단일 출처는 레지스트리다.

| action | `voice_confirm` | 뜻 |
|---|---|---|
| FIN 도메인 action 전부 | `false` | `S-TASK-SLOT`에서 마이크 닫힘. 제출은 화면 버튼(`POST /actions/{id}/complete`)뿐 |
| `LIFE_01_SCHEDULE` · `LIFE_04_SCHEDULE_EDIT` | **`true`** | 진입 화면에서 마이크가 열린다. **예/아니오만 받는다** |

`voice_confirm` action을 열 때 응답 `message`는 **반드시 예/아니오 질문으로 끝난다**
("…화요일 오후 2시 병원, 적어둘까요?"). 이 질문은 LLM이 아니라 **서버 템플릿**이 붙인다.

열려 있는 동안 발화가 오면 서버는 **`is_answer_to_question`으로만** 처리한다:

| `is_answer_to_question` | 처리 |
|---|---|
| `true` | 현재 `ACTION_PROGRESS.field_values`로 **그 자리에서 complete**(앱의 `/complete` 호출 없이) → 등록 결과 문구 + 다음 `next`(`state` 또는 `null`). `context.action_progress_id`가 응답에서 빠지고 앱은 화면을 닫는다 |
| `false` | action `abandoned`(취소), 잡담 분기로 복귀 |
| `null` | **필드를 바꾸지 않고, 새 업무도 열지 않고** 고정 문구 "화면에서 고치시거나, 맞으면 '응'이라고 말씀해 주세요"와 함께 같은 action을 다시 내려보낸다. 이때 `task_candidates`는 **무시한다**(큐에 넣지 않는다) |

★ **음성으로 값을 바꾸는 경로는 없다.** 값 수정은 `PATCH /actions/{id}/fields`(화면)뿐이다.

---

## 5. 개념 구분 — 자주 섞이는 것들

### ⚠️ "슬롯"이 두 뜻으로 쓰인다
- **대화 슬롯 (Slot)**: 업무 단계가 채워야 하는 이름 있는 값 (수취인, 금액, 희망일시)
- **예약 슬롯 (`ORG_SLOT`)**: 지점의 30분 시간대와 가용 인원 카운터

헷갈릴 소지가 있으면 후자를 **"예약 슬롯"**이라고 붙여 쓴다.

### "인증"이 세 가지다 (서로를 대체하지 않는다)
1. **로그인 세션** (`FR-C-AUTH-05`) — Access/Refresh Token. 앱을 쓸 수 있는가
2. **민감정보 게이트** (`FR-C-AUTH-06`) — 마지막 인증 후 **5분** 경과 시 조회 전 재인증
3. **업무 단계 인증** (`SELF_AUTH` 등) — 실행형 업무마다 매 건. **게이트가 유효해도 재사용 안 함**

### 업무 인스턴스 vs 큐 항목 (영속화 경계)

| | 큐 항목 (인메모리) | `TASK_INSTANCE` (관계형) |
|---|---|---|
| 식별자 | `queue_item_id` (세션 로컬) | `instance_id` |
| 생기는 시점 | 발화에서 감지된 순간 (`pending`) | **사용자가 "네"라고 해 `in_progress`로 전환될 때** |
| 사라지는 시점 | 세션 종료 / 업무 종료 시 제거 | 사라지지 않음 |

**영속화 경계 = 실행 전 확인 원칙과 같은 선.** 지나가듯 언급만 한 업무는 DB에 흔적을
남기지 않는다.

### 예약 초안 vs 예약
- **초안(draft)**: 세션 인메모리에만 존재. `RESERVATION` row 없음. **슬롯 차감 없음**
- **예약(`RESERVATION`)**: `FR-S-VISIT-04`의 "예약 신청"에서만 생성. **슬롯 차감이 일어나는 유일한 지점**

---

## 6. 🚫 폐기된 이름 — 절대 쓰지 말 것

옛 원고·옛 커밋에 아직 남아 있다. 발견하면 오른쪽으로 읽는다.

| 폐기 | 현재 |
|---|---|
| `VOICE_SLOT` → `INFO_INPUT` | **action이 아니다** — 필드 타입 `text`/`money`/`date`/`ref` 등 |
| `ADDRESS` (인터페이스로서) | **action이 아니다** — 필드 타입 `place` |
| "인터페이스 레지스트리 8종" | `ACTION_MASTER` 레지스트리 — **게이트 6 + 업무 단계 17** |
| `INTERFACE_MASTER` | `ACTION_MASTER` |
| `INTERFACE_CALL_LOG` | `ACTION_PROGRESS` |
| `TASK_STEP_INTERFACE` | `TASK_STEP_GATE` (게이트 목록 전용) |
| `interface_id` / `interface_progress_id` | `action_id` / `action_progress_id` |
| `POST /interfaces/{...}/result` · `POST /interface-results/*` | `POST /actions/{action_progress_id}/complete` |
| `next.kind: "interface"` | `next.kind: "action"` |
| `TaskHandler` + `InterfaceVerifier` | `ActionHandler` 하나 |
| `TASK_STEP_PROGRESS.slot_values` | `ACTION_PROGRESS.field_values` |
| `PATCH /actions/{id}/slots` | `PATCH /actions/{id}/fields` |
| `SLOTS_INCOMPLETE` | `FIELDS_INCOMPLETE` (400) |
| `STEP_ALREADY_COMPLETED` | `ACTION_ALREADY_COMPLETED` (409) |
| LLM 출력의 `task_candidates[].task_type_id` | `task_candidates[].action_id` |
| `ACTION_MASTER.default_duration_min` | `default_duration_sec` (값 15/60/40/120/180은 **초**) |
| `LIFE_SCHEDULE.event_datetime` | `event_date` (DATE, NOT NULL) + `event_time` (TIME, nullable) |
| `interface_outcome.last_call_id` | `interface_outcome.last_action_progress_id` |
| `com.ieum` (루트 패키지) | `com.kbieum.backend` |
| `SMS_OTP` | `PHONE_VERIFY` |
| `JOINT_CERT` | `CERT_AUTH` |
| `BIOMETRIC` (인터페이스로서) | `SELF_AUTH`의 구현 수단 중 하나 |
| `BRANCH_SELECT` | `PLACE_SEARCH` |
| **길잡이** (우산 이름) | **폐기 — 상위 개념 없음** |
| 길잡이 시스템1 / `giljabi-channel` | **금융접근실패탐지시스템** / `channel` |
| 길잡이 시스템2 / `giljabi-visit` | **방문 최적화 시스템** / `visit` |
| `BRANCH` | `ORGANIZATION` (+ 위치는 `PLACE`) |
| `BRANCH_SLOT` | `ORG_SLOT` (+ `ORG_WEEKLY_SCHEDULE`) |
| `LINKED_ACCOUNT` | `ACCOUNT` |
| `MYDATA_LINK` / 마이데이터 | `ACCOUNT_CONSENT` / **오픈뱅킹 단일 체계** |
| `CONVERSATION_TURN` | `CONVERSATION_MESSAGE` |
| **봉투** / Envelope (한국어 문서에서) | **대화 응답** (코드 클래스명은 `ConversationEnvelope` 유지) |
| `TASK_STEP.required_slot_count` → `slot_schema_key` | `TASK_STEP.action_id` (+ `ACTION_MASTER.field_schema`) |
| 큐 항목의 `instance_id` | `queue_item_id` |
| `chn03_progress_ref` | `task_instance_id` |
| `TASK_INSTANCE.reservation_id` | `RESERVATION.step_progress_id` |
| `RESERVATION.optimized_from_reservation_id` | `optimized_yn` + `optimization_reason` |
| 상태값 한글 (`대기`/`완료`/`예약`) | 영문 스네이크 (`pending`/`completed`/`reserved`) |
| `S-VISIT-SUGGEST-CONFIRM` | `S-RESERVATION-DETAIL` |
| `S-HOME-GUARDIAN`, `S-SIGNUP-ROLE`, `S-INST-*` | **삭제** (보호자 앱·기관 콘솔 폐기) |
| `FR-S-CONV-02` (의도 감지) | FR에서 제거 — 공통 파이프라인이라 `docs/06-domain-rules.md`로 이동 |
| `FR-I-*` (기관 담당자) | 삭제 → `FR-C-VISIT-01` 마스터 데이터 |
| `FR-G-*` (보호자 액터) | `FR-S-GRD-01~03` (연락처로 축소) |
| `FR-S-LIFE-03` | 삭제 (범위 제외) |
| "경량 인증 / 강인증" | "간단 확인 / 본인 인증" |

---

## 7. 사용자에게 절대 노출하지 않는 용어

> 근거: 노션 [「10. 용어집」](https://app.notion.com/p/3d421aaa2bcb81469c63db5cb594cae8)

**슬롯 · 인터페이스 · 채널 판정 · 점수 · 가중치** — 어떤 화면 문구·음성에도 나오면 안 된다.

| 쓰지 않음 | 대신 |
|---|---|
| 인증, 본인인증 | 확인 |
| 계좌 이체, 출금 | 보내기 |
| 승인, 실행 | 처리, 해드리기 |
| 비대면 / 대면 | 여기서 / 지점에 가서 |
| 세션이 만료되었습니다 | 시간이 좀 지나서 다시 확인이 필요해요 |
| 오류가 발생했습니다 | 지금은 잘 안 되네요 |
