# BE 07. 판정 · 방문 · 일정 (레인 B)


## 0. 이 레인의 특징

- **발표의 차별점 두 개(FAFDS · 방문 최적화)가 전부 여기 있다.**
- `channel/rule`과 `visit`은 **순수 계산 로직(외부 의존 없음)으로 유지한다** —
  단위 테스트로 검증하기 쉽고, 룰 기반을 택한 이유가 여기서 실제 이득이 된다.
- **LLM을 쓰지 않는다.** 핵심 판정에 LLM을 쓰지 않기로 한 결정이 이 모듈의 전제다.

---

## 1. `channel/master` — 마스터 데이터

세 테이블(`TASK_TYPE` / `TASK_STEP` / `ACTION_MASTER`)의 시드가 이 모듈 소유다.
값은 **`ieum-spec/shared/06-actions-and-fields.md` 2절 표**와 **`ieum-spec/shared/07-constants.md` 1절**이 단일 출처.

⚠️ **2026-09-08부터 다단계 업무유형은 없다.** `FR-S-FIN-07`이 완전대면 1단계로 바뀌면서
(`kb-algorithm-study/ieum-spec#2`) `TASK_STEP.step_order`가 2 이상인 행이 시드에 남지
않는다.

⚠️ **`TASK_TYPE`은 LIFE를 포함한 전 도메인을 덮는다.** LIFE 업무도 `TASK_INSTANCE`를
만들지 않으면 개인화 점수가 FIN 이력만 반영한다.

---

## 2. `channel/rule` — CHN-01 채널 판정

### 2-1. 순수 함수로 유지한다

```java
// 외부 의존 없음 — 마스터 데이터를 인자로 받는다
public ChannelVerdict judge(TaskStep step, InterfaceRegistry registry) { ... }
public TaskChannelVerdict judgeTask(List<StepVerdict> steps) { ... }
public int difficulty(TaskType type, InterfaceRegistry registry) { ... }
```

규칙 자체는 `docs/backend/10-channel-visit-rules.md` 1-3절 의사코드 그대로.

### 2-2. ⚠️ 구현 시 놓치기 쉬운 것

| 항목 | 주의 |
|---|---|
| `FR-S-FIN-07`·`FR-S-FIN-08~10` | **규칙을 적용하지 않고 항상 `완전대면`을 반환한다.** 규칙대로 계산하면 해당 단계가 비대면으로 나온다 — 서비스 범위의 설계 결정이지 규칙의 결과가 아니다 (FIN-07은 2026-09-08부터, `kb-algorithm-study/ieum-spec#2`) |
| 전체 난이도 | `Σ(필수 필드 개수) + Σ(필드 타입 난이도) + Σ(게이트 난이도)`. 실값은 `ieum-spec/shared/07-constants.md` 1절, 계산식은 `backend/10-channel-visit-rules.md` 1-4절 |
| `channel_verdict` 캐시 | 🔲 컬럼에 저장할지 매번 계산할지 미확정. **저장하면 마스터 변경 시 재계산/무효화 로직이 필요하다** |
| 필드 개수 | `ACTION_MASTER.field_schema`에서 **유도**한다 (필수 필드만). 컬럼으로 이중 저장하지 않는다 |

### 2-3. 단위 테스트로 못박을 것
- `FR-S-FIN-07` → **`완전대면`** (규칙을 우회하는지), 방문 필요 단계 = [단계1(유일)]
- `FR-S-FIN-04` → `완전비대면`, 난이도 6
- `FR-S-FIN-06` → 난이도 8
- `FR-S-FIN-09` → **`완전대면`** (규칙을 우회하는지)

---

## 3. `channel/rule` — CHN-02 개인화 점수

### 3-1. 입력 소스

| 요인 | 소스 |
|---|---|
| 과거 성공률 | `TASK_TYPE_SUCCESS_RATE` (없으면 22점) |
| 누적 숙련도 | `PERSONALIZATION_PROFILE` |
| 보호자 개입 | `GUARDIAN_INTERVENTION_LOG` → ⚠️ **해커톤은 항상 만점 10 고정** |
| 재시도 횟수 | **① 진입 발화의 `stt_meta.retry_count`** + **② 업무 중 같은 필드의 반복 갱신** (아래) |
| 혼란 표현 | **서버**가 발화 텍스트 보고 판정. 업무 중에는 마이크가 닫혀 진입 발화에서만 |
| 도움 요청 | 대기 중에는 발화 판정, **업무 중에는 `POST /actions/{id}/help`** — 분류 오류 없음 |
| 업무 난이도 | CHN-01의 전체 난이도 |

실시간 신호 카운트는 **세션 인메모리**에 둔다(`realtime_signals`). 세션 종료 시 폐기하고
**정적 프로필로 승격하지 않는다.**

### 3-2. 재시도 신호의 두 출처

**① 진입 발화 — 클라이언트 보고 (`stt_meta.retry_count`)**
서버가 오디오를 보지 못하므로 인식 실패 판정을 대신할 수 없다.
**점수를 조작해도 얻을 이득이 없는(오히려 대면으로 전환될 뿐인) 값**이라 신뢰해도 무방하다.

**② 업무 진행 중 — ★ 서버가 직접 센다**

업무 중에는 마이크가 닫혀 STT 재시도가 발생하지 않는다. 대신 **같은 필드가 반복 갱신되는
것**이 같은 의미의 신호다 — 값을 넣었다 지웠다 하는 사용자는 헤매고 있는 것이다.

```
PATCH /actions/{id}/fields 로 이미 채워진 키가 다시 들어올 때마다
  → realtime_signals.retry += 1   (세션 인메모리, 기존 구조 그대로)
```

★ **이쪽이 더 낫다** — 클라이언트 보고를 신뢰하는 전제가 필요 없고, 서버가 어차피 받는
요청에서 세므로 **새 API도 새 필드도 없다.**

### 3-3. 계산 시점

★ **0. 진입 조건 — `TASK_TYPE.domain == 'FIN'`.** 아니면 계산 자체를 하지 않는다
(`docs/backend/10-channel-visit-rules.md` 1-0절). 잡담·생활 일정에는 점수가 없다.

1. 대화 시작 시점 — 정적 프로필만
2. **진행 중 매 턴 재계산** — CHN-02는 **업무 도중 상태가 바뀔 수 있는 유일한 판정 레이어**

⚠️ **`realtime_signals`(재시도·혼란 표현·도움 요청)는 세션 단위로 누적되지만, 점수로
환산되는 것은 FIN 업무가 진행 중일 때뿐이다.** 잡담 중의 재시도가 다음 금융 업무의 점수를
깎는 것은 의도된 동작이다 — 같은 세션 안에서 사용자가 계속 힘들어하고 있다는 신호이므로.

### 3-4. 임계값 미만일 때
- **조용히 전환하지 않는다.** `next{kind:"state", id:"CHANNEL_SWITCH_SUGGESTED"}`로 확인.
- ★ **응답 `data`에 전환 사유를 담는 필드를 만들지 않는다.** 이유를 내려보내면 클라이언트가
  화면에 그릴 유혹이 생긴다.
- `message`는 **고정 템플릿**으로 만든다 (`04-conversation-pipeline.md` 5-2절 금지 표현).
- 사용자가 "계속 해보기"를 고르면 **같은 업무 인스턴스 안에서는 다시 제안하지 않는다** —
  플래그를 인스턴스 단위로 세션에 둔다.

### 3-5. ★ 검산 테스트를 반드시 쓴다
`ieum-spec/shared/07-constants.md` 4절의 페르소나 3명이 각각 **86 / 61 / 58**이 나오는지,
B가 "재시도 1 + 혼란 1"에서 **47**로 떨어지는지 단위 테스트로 고정한다.
**시나리오 3-B가 이 값에 의존한다.**

---

## 4. `channel/progress` — CHN-03 진행 추적

### 4-1. `TaskProgressPort` 구현

```
createInstance(userId, sessionId, taskTypeId)
  → TASK_INSTANCE insert (status=in_progress)
  → ★ TASK_STEP_PROGRESS를 전 단계 미리 pending으로 insert
  → current_step_id = 첫 단계
```

⚠️ **전 단계를 미리 만드는 것이 중요하다.** 도달할 때 만들면 `S-RESERVATION-LIST`의
"예약 미정"(`pending_visits`) 조회가 불가능하다 — row 자체가 없으므로.
단계가 최대 2개라 비용도 없다.

### 4-2. 상태 전이
전이표는 `ieum-spec/shared/06-actions-and-fields.md` 4-3절 그대로 구현한다.

★ **핵심 세 가지**:
1. **인증 실패는 단계 상태를 바꾸지 않는다** — `pending` 유지, 재시도 무제한
2. **`abandoned`와 `failed`를 반드시 구분한다** — 성공률 분모에서 `abandoned`를 제외해야 한다
3. **대면 단계는 예약이 확정되는 시점에 `completed`로 처리한다** — 실제 방문 여부는 추적하지
   않는다. 안 그러면 모든 대면 업무가 영원히 `in_progress`로 쌓여 성공률이 오염된다

### 4-3. `ACTION_PROGRESS`
`payload`가 `ACTION_MASTER.field_schema`를 그대로 따르므로 **신호 프로토콜의
요청·응답이 곧 감사 가능한 호출 기록이 된다** — 별도 로깅 스키마를 만들 필요가 없다.

---

## 5. `visit/organization` — 지점 · 예약 슬롯

### 5-1. 슬롯 생성 배치
`ORG_SLOT`을 **수기로 넣지 않는다.** `ORG_WEEKLY_SCHEDULE` 템플릿에서 **향후 4주치**를
생성하는 배치가 만든다 (앱 기동 시 + 매일 새벽).

시드는 **템플릿까지만** 책임진다.

⚠️ **데모 당일 날짜가 슬롯 생성 범위 안에 있어야 한다.** 4주치를 미리 만들어두므로 평소엔
문제없지만, DB를 오래 안 갈아엎었다면 확인할 것.

### 5-2. 슬롯 구성 (`ieum-spec/shared/07-constants.md` 2절)
30분 단위 · 슬롯당 2명 · 월~금 09:00~16:00 (점심 12:00~13:00 제외) · 하루 12칸

### 5-3. ★ 카운터가 움직이는 지점은 두 곳뿐 (슬롯 하나가 아니라 N칸 단위)
```
FR-S-VISIT-04 확정 → 슬롯 N칸의 available_count −1 (한 트랜잭션)   ← 유일한 차감
FR-S-FIN-13   취소 → 그 예약이 점유했던 슬롯 N칸의 available_count +1
```
**동시성 처리도 확정 지점 한 곳만 보면 된다.** N칸 전부에
`UPDATE ... WHERE available_count > 0`을 적용하고, **영향받은 행 수가 N과 다르면**
(일부 칸이 이미 찼거나 동시 요청과 부딪힌 경우) 트랜잭션을 롤백하고
`409 SLOT_UNAVAILABLE` — N칸 중 일부만 차감된 채 반쯤 확정되는 상태를 만들지 않는다.

### 5-4. ★ 슬롯 가용성 판단은 항상 "필요 칸 수(N)만큼 연속"이 기준
`FR-S-FIN-09`(대출 상담, 45분)처럼 N>1인 업무는 시작 슬롯 하나의 `available_count`만
봐서는 안 된다 — 아래 조건을 **전부** 만족해야 그 시작 슬롯을 "가용"으로 본다.

```
N = duration_to_slot_count(business_type)   # ieum-spec/shared/07-constants.md 2절 표가 출처
candidate = 시작 슬롯 후보
슬롯들 = [candidate, candidate+1칸, ..., candidate+(N-1)칸]   # 같은 org_id·같은 slot_date

가용 ⟺ len(슬롯들) == N                                    # 그 날 슬롯이 N개만큼 존재
       AND 모든 i에 대해 슬롯들[i].end_time == 슬롯들[i+1].start_time   # 연속(끊김 없음)
       AND 모든 슬롯의 available_count > 0                  # 전부 자리 있음
```

슬롯은 애초에 영업시간(월~금 09:00~16:00)·점심시간(12:00~13:00) 제외 구간에만
생성되므로(5-1절), **연속성 검사 하나로 점심시간·영업종료를 걸치는 조합이 자동으로
빠진다** — 예를 들어 11:45 시작 45분 상담은 12:00~12:30 칸이 아예 없어서 연속 조건을
만족하지 못하고, 15:30 시작 45분 상담은 16:00~16:30 칸이 그 날 생성되지 않아 역시
탈락한다.

**이 판단은 한 곳에서만 구현하고 아래 세 지점이 전부 그것을 호출한다** — 로직이
갈라지면 한쪽만 고치고 잊는 사고가 난다:
- `FR-C-VISIT-02` 초안 자동 생성 (6-1절)
- `FR-S-VISIT-03` 최적화 후보 탐색 (`backend/10-channel-visit-rules.md` 6-2절의
  `예약_가능_슬롯_조회`)
- `PATCH /reservations/draft`로 슬롯을 직접 바꿀 때

`FR-S-VISIT-04` 확정 시점에는 **같은 조건을 트랜잭션 안에서 다시 검증**한다 — 위
세 지점의 판단은 확정 전 조회 시점 기준이라, 그 사이 다른 요청이 끼어들 수 있다
(5-3절의 행 수 검증이 이 재검증의 실질적인 구현이다).

---

## 6. `visit/reservation` — 예약 생애주기

### 6-1. VISIT-02 초안 자동 생성
- 지점: **거주지 좌표**(`USER.home_address_id`)에서 최근접 1개
- 일시: 그 지점에서 **필요 슬롯 칸 수(N)만큼 연속으로 빈 가장 이른 시작 슬롯**
  (5-4절 기준. 희망일시 슬롯이 있으면 그에 가장 가까운 것)
- **슬롯 차감 없음. 관계형 row 없음.** 세션 객체의 `reservation_draft`에 저장
- 실패(거주지 미등록·전 지점 만석) → 초안 없이 진행, `draft_ready: false`

### 6-2. VISIT-03 최적화 (①~④)
알고리즘·임계값은 `docs/backend/10-channel-visit-rules.md` 6절 그대로.

⚠️ **구현 시 놓치기 쉬운 것**:
- **후보 슬롯 탐색도 5-4절 기준(연속 N칸)을 그대로 따른다** — 시작 슬롯 하나의
  `available_count`만 보면 45분 대출 상담처럼 N>1인 업무에서 뒤 칸이 다른 예약과 겹칠
  수 있다
- **`source: "user_selected"`인 초안은 덮어쓰지 않는다** — 사용자가 명시적으로 고른 값을
  시스템이 되돌리면 안 된다
- **시각이 없는 일정을 후보에서 제외하지 않는다** — 추정 규칙을 적용해 계속 진행하고
  `time_estimated: true`를 실어 보낸다
- **후보 지점이 현재 초안 지점보다 가까울 때만 제안** — 더 나아지지 않는 변경은 제안 자체를 안 함
- **어느 분기로 끝나든 초안을 ⑤로 넘긴다** — 시스템이 조용히 확정하는 경로는 없다
- `SchedulePort`로 `LIFE_SCHEDULE`을 읽는다 (같은 레인이지만 모듈은 다르다)

### 6-3. VISIT-04 확정
```
POST /reservations { step_progress_id, org_id, slot_id }   # slot_id = 시작 슬롯
  → 트랜잭션 시작
  → N = duration_to_slot_count(business_type)                       # 5-4절
  → slot_id부터 org_id·같은 slot_date 안에서 N개 연속 슬롯 재조회·재검증 (5-4절 조건)
     → 연속 N칸을 못 채우면(그새 점심/영업종료로 끊기거나 그만큼 안 남으면)
        409 + 초안을 다음 가용 시작 슬롯으로 갱신
  → UPDATE ORG_SLOT SET available_count = available_count - 1
       WHERE slot_id IN (그 N개) AND available_count > 0
     → 영향받은 행 수 ≠ N이면(동시 요청이 일부만 채감) 트랜잭션 롤백 + 409 SLOT_UNAVAILABLE
  → RESERVATION insert (status=reserved, optimized_yn, optimization_reason,
       visit_datetime=N칸 중 첫 슬롯의 start_time)
  → RESERVATION_SLOT N행 insert (slot_order 0..N-1)
  → TASK_STEP_PROGRESS.status = completed   ★ 대면 단계의 완료 정의
  → 남은 단계 없으면 TASK_INSTANCE.status = completed
  → 세션의 reservation_draft 비움
  → 트랜잭션 커밋
  → (스트레치) 등록된 보호자에게 SMS
  → TurnResumePort로 대화 응답 생성 → 202 { request_id }
```

**멱등**: 같은 `step_progress_id` 재요청이면 **기존 예약으로 대화 응답을 재생성**한다
(중복 예약을 만들지 않는다).

**취소(`FR-S-FIN-13`)**: `status=cancelled` + 그 예약의 `RESERVATION_SLOT` 전부에 대해
`available_count +1` (N칸 전부 복원).
**이미 취소된 예약이면 에러 대신 성공으로 처리**(멱등) — 복원을 두 번 하지 않도록
상태를 먼저 확인한다.

---

## 7. `schedule/life` — 생활 일정

### 7-1. 등록 API가 없다
등록은 `LIFE_01_SCHEDULE` action으로 이뤄진다(`ActionHandler` 구현체) — 음성·화면 어느 쪽으로 채우든 같다.
일정 저장에 성공한 뒤 `TaskProgressPort.completeStep()`으로 LIFE 업무 단계를 완료한다.
필드 형식이나 장소가 잘못된 경우 `failure_mode=envelope`에 맞춰 `FAILED` 결과로 안내하며,
일정이나 단계 상태를 변경하지 않는다.

### 7-2. 자동 감지 (`source: "auto"`)
계좌 연동 데이터에서 금융 일정을 감지한다:

| 카테고리 | 소스 |
|---|---|
| 연금 수령일 | `TRANSACTION` 중 연금 입금 이력 |
| 카드값 결제일 | `CARD.payment_due_day` |
| 보험료 납부일 | `INSURANCE_POLICY.next_payment_date` |
| 공과금·예적금 만기·대출 상환일 | `TRANSACTION` / 목데이터 |

★ **등록 전 확인이 필요하다** — 자동 감지도 조용히 저장하지 않는다.

### 7-3. `source`가 바뀌는 규칙
`auto`인 일정도 수정 가능하고, **수정하면 `manual`로 바뀐다** — 다음 동기화가 사용자 수정을
덮어쓰지 않게 하기 위해.

### 7-4. 장소
장소가 언급되는 개인 일정은 필드 타입 `place`로 확정해 `address_id`로 저장한다.
**해커톤은 지오코딩 없이 좌표 하드코딩 매핑.**
이 좌표가 **VISIT-03의 입력**이 된다.

일정 모듈은 `ADDRESS`를 직접 조회하지 않는다. `AddressPort`로 `address_id`의 표시 문구와
좌표를 조회하며, 등록·수정 시 존재하는 주소인지 같은 포트로 검증한다.

⚠️ **장소가 바뀌어도 이미 확정된 예약을 자동으로 바꾸지 않는다.** 초안 단계였다면 다음
계산에 반영된다.

### 7-5. LIFE-04 수정·삭제 action

필드 계약은 `ieum-spec/shared/06-actions-and-fields.md`, 요청 예시와 처리 결과는
`ieum-spec/shared/04-endpoints.md` 5절을 따른다. `LifeScheduleEditActionHandler`는
`voice_confirm` 확인이 끝난 완료 호출에서만 일정을 변경하며, 저장 성공 후
`TaskProgressPort.completeStep()`을 호출한다. 수정은 전달된 값만 반영하고 `source`를
`manual`로 바꾼다. 삭제 시 DB의 FK 연쇄 삭제로 예약된 알림 이력도 함께 제거한다.

---

## 8. `schedule/notify` — 알림 (LIFE-02)

| 항목 | 값 |
|---|---|
| 수단 | **FCM 푸시** |
| 금융 일정 | **1일 전 09:00 + 당일 09:00** |
| 개인 일정 | **당일 09:00**, 시각이 있으면 **1시간 전** 추가 |
| 중복 방지 | `SCHEDULE_NOTIFICATION` 발송 이력 row |
| 탭 시 이동 | `/schedules/:id` |

페이로드는 `ieum-spec/shared/04-endpoints.md` 7-2절.

**`transfer_resolved` 알림도 이 모듈이 발송한다** (`finance`가 `unknown`을 확정했을 때).

---

## 9. 구현 체크리스트

- [ ] 마스터 시드 3종 (`TASK_TYPE`/`TASK_STEP`/`ACTION_MASTER`) — `FR-S-FIN-07`도 다른
      FIN 업무처럼 1단계 (2026-09-08부터, `kb-algorithm-study/ieum-spec#2`)
- [ ] CHN-01 순수 함수 + 단위 테스트 (2-3절)
- [ ] `FR-S-FIN-07`·`FR-S-FIN-08~10`이 규칙을 우회해 `완전대면`을 반환하는지
- [ ] CHN-02 점수 계산 + **페르소나 검산 테스트 (86/61/58, B가 47로)**
- [ ] `S-CHANNEL-SWITCH-SUGGEST` `data`에 **사유 필드가 없는지**
- [ ] "계속 해보기" 후 같은 인스턴스에서 재제안하지 않는지
- [ ] `TaskProgressPort` — **인스턴스 생성 시 전 단계 미리 pending**
- [ ] 상태 전이표 (인증 실패는 상태를 안 바꾼다 / `abandoned` ≠ `failed`)
- [ ] **대면 단계는 예약 확정 시 `completed`**
- [ ] 슬롯 생성 배치 (4주치)
- [ ] **N>1 업무(FR-S-FIN-09)의 슬롯 가용성 판단이 항상 연속 N칸 기준인지 (5-4절)** —
      단일 슬롯 카운트만 보는 경로가 하나라도 남아있지 않은지 확인
- [ ] VISIT-02 초안 (거주지 기준, 차감 없음, 세션 인메모리)
- [ ] VISIT-03 4단계 + **`user_selected` 덮어쓰지 않기**
- [ ] VISIT-04 트랜잭션 (N칸 재검증 → N칸 차감 → RESERVATION+RESERVATION_SLOT insert →
      단계 완료) + **영향받은 행 수 ≠ N이면 롤백 + 409** + **409 시 초안 갱신**
- [ ] 취소 시 그 예약의 슬롯 N칸 전부 복원 + 멱등
- [ ] `GET /reservations`의 `pending_visits`가 조회되는지
- [ ] 일정 자동 감지 + **등록 전 확인**
- [ ] FCM 발송 시점 (금융 2회 / 개인 1~2회) + 중복 방지
