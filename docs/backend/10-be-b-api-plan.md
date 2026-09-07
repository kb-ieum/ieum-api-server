# BE-B API 명세 · 구현 순서

기준: 현재 저장소의 [HTTP 계약](../03-api-contract.md), [엔드포인트](../04-endpoints.md),
[도메인 규칙](../06-domain-rules.md), [B 구현 설계](07-channel-visit-schedule.md).
아래 요청·응답은 기존 계약을 정리한 것이며 새로운 엔드포인트를 제안하는 문서가 아니다.
명세 변경 시 원본과 이 문서를 함께 갱신한다.

## 1. 범위와 공통 규약

- Base URL: `/api/v1`. 로그인 사용자 `Authorization: Bearer <access_token>` 및 `X-Device-Id` 사용.
- JSON 키는 `snake_case`. 사용자 소유 리소스만 접근 가능하며 타 사용자 ID 접근을 검증한다.
- 리소스 조회·수정은 `200`, 본문 없는 삭제는 `204`.
- 예약 확정·취소처럼 대화로 이어지는 요청은 `202 {request_id, poll_after_ms}` 후
  A의 `GET /conversations/messages/{request_id}`로 폴링한다.
- 일시는 ISO 8601 offset 포함, 표시 문구는 한국 시간. 날짜만 있는 일정은 시각을 억지로 채우지 않는다.
- 공통 오류는 `contract/error/ErrorCode`를 사용한다. 본 문서의 오류에 더해 공통 인증·입력 검증을 적용한다.

| 도메인 | 직접 구현할 REST | 공통 경로로 처리할 기능 |
|---|---:|---|
| channel | 0개 | CHN-01 채널/난이도, CHN-02 점수, CHN-03 진행 추적 |
| visit | 7개 | 초안 생성/최적화, PLACE_SEARCH, 예약 확정·취소 서비스 |
| schedule | 4개 | LIFE_01_SCHEDULE 등록, LIFE_04_SCHEDULE_EDIT 수정·삭제, 자동 일정 감지·FCM |

## 2. 공통 action 연결

A가 담당하는 `GET /actions/{action_progress_id}`, `PATCH /actions/{action_progress_id}/fields`,
`POST /actions/{action_progress_id}/complete`, `POST /actions/{action_progress_id}/help`를 재사용한다.
B가 동일 컨트롤러를 만들지 않는다. 요청/응답 전체는 [엔드포인트 3-B절](../04-endpoints.md)을 따른다.

| B 기능 | 내부 연결 및 책임 |
|---|---|
| CHN-01 | 금융 업무의 마스터 스냅샷 → 단계별 REMOTE/IN_PERSON, 전체 판정, 난이도, 방문 단계, 실행 가능한 비대면 단계 |
| CHN-02 | CHN-01 결과 + 정적 프로필 집계 점수 + 세션 신호 → 점수와 전환 제안 여부. 응답 생성은 A |
| CHN-03 | 동결된 `TaskProgressPort` 구현. 업무 생성 시 모든 단계 pending 생성, 완료/실패/포기 기록 |
| PLACE_SEARCH | `ActionHandler`로 후보 제시·`selected_org_id` 확정. 공통 complete 경로 사용 |
| LIFE_01_SCHEDULE | `title`, `date`, 선택 `time`·`place`를 수집하고 사용자 확인 후 저장. 별도 POST /schedules 없음 |
| LIFE_04_SCHEDULE_EDIT | 대상 `schedule` 선택 후 수정/삭제 확인. voice_confirm에서는 예/아니오만 처리 |
| FCM | `schedule_reminder` 및 금융 결과 알림. `POST /devices/fcm-token`은 현재 엔드포인트 7절의 C 소유이며 B는 등록된 토큰을 이용 |

CHN-01/02는 LIFE와 FIN-14 안내에 적용하지 않는다. CHN-02는 비대면 단계에서만 평가한다.
55점 미만이어도 즉시 전환하지 않으며 `CHANNEL_SWITCH_SUGGESTED`로 확인한다.
계속 진행을 선택한 업무 인스턴스는 재제안하지 않는다. 이 플래그와 신호의 저장은 A 세션 연동 작업이다.

## 3. 직접 구현할 엔드포인트 요약

| 메서드 | 경로 | 요청 | 성공 |
|---|---|---|---|
| GET | /reservations/draft | 없음, 현재 세션 초안 | 200 draft |
| PATCH | /reservations/draft | org_id 또는 slot_id 하나 | 200 draft |
| POST | /reservations | step_progress_id, org_id, slot_id | 202 대화 접수 |
| GET | /reservations | 없음 | 200 reservations, pending_visits |
| DELETE | /reservations/{reservation_id} | 경로 ID | 202 대화 접수 |
| GET | /branches | lat/lng 선택, date | 200 branches, distance_origin |
| GET | /branches/{org_id}/slots | date 필수 | 200 org_id, date, slots |
| GET | /schedules | from 선택(기본 오늘) | 200 schedules |
| GET | /schedules/{schedule_id} | 경로 ID | 200 일정 상세 |
| PATCH | /schedules/{schedule_id} | 바꿀 필드만 | 200 갱신된 일정 |
| DELETE | /schedules/{schedule_id} | 경로 ID | 204 |

`GET /branches`의 date 생략 기본값과 일정 PATCH 전체 허용 키·null 의미는 원본에서
완전히 열거되지 않았다. 해당 도메인 구현 때 요청 DTO를 확정하며 임의의 기본값을 추가하지 않는다.

## 4. 도메인별 구현·커밋 순서

1. **channel 계산부 (이번 작업)**: CHN-01 입력 모델·판정·난이도·선처리 후보,
   CHN-02 점수·임계값·재제안 억제 입력, YAML 설정 바인딩, 단위 테스트.
2. **channel 저장·연결**: TASK_TYPE/TASK_STEP/TASK_STEP_GATE 마스터,
   공유 ACTION_MASTER 시드와 조회 경계 합의, V2xx 마이그레이션,
   TaskProgressPort 구현, ACTION_PROGRESS 비밀 필드 제외, 트랜잭션·상태 전이 테스트.
3. **visit**: 지점·영업시간·연속 슬롯 → 초안 → 일정 기반 최적화 → 확정/취소 → 목록/API.
   확정 시 N칸 원자적 차감·멱등성, 취소 시 N칸 복원 테스트.
4. **schedule**: 일정 저장·조회·수정·삭제 → LIFE action 핸들러 → 금융 일정 자동 감지 → FCM.

각 번호 안에서도 독립 기능별로 `feat : 한글 설명` 커밋을 만든다.
한 도메인 작업의 커밋을 한 이슈·한 PR로 묶고, 다음 도메인은 다음 묶음으로 진행한다.
이번 브랜치는 `feat/be-b-channel`; 이슈 번호 발급 후 브랜치 이름을 변경할 수 있다.
이번에는 로컬 커밋과 테스트까지만 하며 이슈 생성·PR 생성·푸시는 하지 않는다.

### 이번 구현의 정확한 경계

- `ChannelTask`는 마스터 조회 결과를 받는 내부 입력이며 영속 마스터나 하드코딩된 운영 시드가 아니다.
- `ChannelRuleEvaluator`는 필수 필드 수 + 필수 필드 타입 가중치 + 게이트 마스터 가중치 공식을 구현한다.
- `ChannelScoreEvaluator`는 이미 집계한 0~70 정적 점수를 입력받는다.
  65/40/37 입력으로 86/61/58을 검산하지만, 원시 가입일·완료건수·성공률 집계 구현 완료를 의미하지 않는다.
- HTTP 컨트롤러·DB·TaskProgressPort·A 세션 연결은 후속 범위다. 현재 규칙 빈을 외부 모듈에서 직접 주입하지 않는다.
  연결용 contract 추가가 필요하면 실제 변경안을 작성하고 팀 확인 후 진행한다.
- `contract`, `common`, 운영 시드 변경 없음.

### 후속 연결 시 확인할 문서 경계

시나리오 서술 보완은 이번 구현의 선행조건으로 두지 않는다. 다만 아래 차이는 마스터/저장 연결 전에 확인한다.

- ACTION_MASTER 시드 소유가 B 문서와 A 파이프라인/빌드 순서에서 중복된다. 같은 시드를 두 레인이 만들지 않는다.
- 조회 FIN-01~03은 SELF_AUTH 게이트가 있지만 상수 예시에는 사전 게이트 제외로 0/2가 적혀 있다.
  현재 계산기는 상수 문서의 **공식 우선** 규칙대로 전달된 게이트 가중치를 합산한다.
  조회 사전 인증을 입력에 포함할지, 난이도에서 제외할지 마스터 어댑터 구현 전에 확인한다.
- 원시 페르소나 이력으로 계산한 숙련도와 예시 시작 점수는 일치하지 않아 집계 어댑터는 아직 만들지 않았다.
- 예약 재취소는 엔드포인트 문서에 409, 일부 내부 설계에는 멱등 성공으로 적혀 있다.
  아래 API는 엔드포인트 문서의 409를 옮겼으며, 예약 구현 전에 팀 계약을 확인한다.

## 상세 HTTP 명세

이하 내용은 `docs/04-endpoints.md`의 B 담당 5·6절을 옮겼다.

## 5. 일정 (LIFE) 〔리소스〕 — 레인 B

⚠️ **등록 API가 없다.** 일정 등록은 음성 대화로 이뤄지므로 3절 경로를 탄다.
여기 있는 것은 **결과 확인과 화면에서의 수정**뿐이다.

#### `GET /schedules` · `FR-S-LIFE-01/02` — 쿼리 `?from=YYYY-MM-DD` (기본 오늘), 다가오는 순
```jsonc
// 200
{ "schedules": [
    { "schedule_id": "sc_...", "title": "병원", "category": "병원",
      "source": "manual",                          // "manual" | "auto"
      "event_date": "2026-09-15", "event_time": null,   // 시각은 없을 수 있다
      "event_datetime_display": "9월 15일 (화)",
      "address": { "address_id": "ad_...", "address_text": "○○정형외과",
                   "lat": 37.5012, "lng": 127.0396 },
      "notification": { "scheduled_at": "2026-09-15T09:00:00+09:00", "sent": false } },
    { "schedule_id": "sc_...", "title": "카드값 결제일", "category": "카드값",
      "source": "auto", "event_date": "2026-09-14", "event_time": null,
      "event_datetime_display": "9월 14일 (월)", "address": null,
      "notification": { "scheduled_at": "2026-09-13T09:00:00+09:00", "sent": false } } ] }
```

#### `GET /schedules/{schedule_id}` — 목록 항목 스키마 + `created_at`

#### `PATCH /schedules/{schedule_id}` · `FR-S-LIFE-04`
```jsonc
// 요청 — 바꿀 필드만
{ "title": "○○정형외과", "event_time": "15:00" }
// 200 — 갱신된 일정 전체
```
- `source: "auto"`인 일정도 수정 가능. **수정하면 `source`가 `manual`로 바뀐다** —
  다음 동기화가 사용자 수정을 덮어쓰지 않게 하기 위해.
- **장소가 바뀌어도 이미 확정된 예약을 자동으로 바꾸지 않는다.** 초안 단계였다면 다음 계산에 반영.

#### `DELETE /schedules/{schedule_id}` → `204` (예약된 알림도 함께 취소)

---

## 6. 예약 · 지점 (VISIT) — 레인 B

### 6-1. 예약 초안 — **초안은 조회·수정만, 확정할 때만 대화 응답**

> `FR-S-FIN-08~10`(상담 예약)도 **이 경로를 그대로 쓴다.** 전용 엔드포인트·화면이 없고
> `business_type`으로만 갈린다.

#### `GET /reservations/draft` 〔리소스〕 · `FR-C-VISIT-02`
```jsonc
// 200
{ "draft": {
    "task_instance_id": "ti_...",
    "step_progress_id": "pg_...",              // 확정 시 멱등성 키로 되돌려준다
    "business_type": "FR-S-FIN-07",
    "org": { "org_id": "org_...", "name": "○○지점", "address": "서울 ○○구 ○○로 12",
             "lat": 37.5, "lng": 127.0, "distance_m": 820, "distance_display": "걸어서 10분" },
    "slot_id": "sl_...",
    "visit_datetime": "2026-09-15T15:30:00+09:00",
    "visit_datetime_display": "9월 15일 (화) 오후 3시 30분",
    "source": "visit03_optimized",             // auto_nearest | visit03_optimized | user_selected
    "optimization_reason": "화요일 병원 가시는 길에 있어서요",   // null 가능
    "time_estimated": true,
    "preparation": ["신분증"],
    "expected_duration_min": 10,
    "receipt_number": "2026-0913" } }        // 앞 단계에서 발급됐으면. 없으면 null
```
실패: `404 NOT_FOUND` — 초안 없음(대면 단계가 없거나 세션이 끊김) → 클라이언트는
`S-RESERVATION-LIST`의 "예약 미정"에서 다시 시작.

- **초안은 세션 인메모리**라 경로에 세션 ID가 없다 (토큰으로 식별).
- `source: "user_selected"`인 초안은 이후 `FR-S-VISIT-03`이 다시 돌아도 **덮어쓰지 않는다.**

#### `PATCH /reservations/draft` 〔리소스〕 · `FR-S-VISIT-04`
```jsonc
// 요청 — 둘 중 하나만
{ "org_id": "org_..." }     // 지점 변경 → 그 지점의 가장 이른 가용 슬롯으로 시각 재계산
{ "slot_id": "sl_..." }     // 같은 지점의 다른 시각
// 200 — 갱신된 draft (GET과 동일 스키마, source는 "user_selected"로)
```
**아무것도 확정되지 않는다. 슬롯 차감도 없다.**
실패: `409 SLOT_UNAVAILABLE` · `404 NOT_FOUND`

#### `POST /reservations` 〔대화 응답〕 · `FR-S-VISIT-04` — ★ **여기서만 예약 생성 + 슬롯 차감**
```jsonc
// 요청
{ "step_progress_id": "pg_...",   // 멱등성 키 (draft에서 받은 값)
  "org_id": "org_...", "slot_id": "sl_..." }
// 202 → 폴링 → "네, ○○지점 9월 15일 오후 3시 반으로 예약했어요. 신분증만 챙겨 가세요."
```
실패:
- `409 SLOT_UNAVAILABLE` — 신청 순간 만석. **서버가 초안을 다음 가용 슬롯으로 갱신해두므로**
  클라이언트는 `GET /reservations/draft`로 다시 받아 재표시. **조용히 다른 시각으로 예약하지 않는다.**
- 같은 `step_progress_id` 재요청 → 이미 확정됐으면 **기존 예약으로 대화 응답 재생성** (중복 예약 없음)

**부수효과**: 등록된 보호자가 있으면 이 시점에 SMS 발송 (`FR-S-GRD-03`, 스트레치).
클라이언트가 트리거하는 API를 두지 않는다.

#### `GET /reservations` 〔리소스〕 — 확정 예약 + **"예약 미정" 대면 단계**
```jsonc
// 200
{ "reservations": [
    { "reservation_id": "rs_...", "status": "reserved",
      "business_type": "FR-S-FIN-07", "business_name": "통장 재발급",
      "org": { "org_id": "org_...", "name": "○○지점", "address": "..." },
      "visit_datetime": "2026-09-15T15:30:00+09:00",
      "visit_datetime_display": "9월 15일 (화) 오후 3시 30분",
      "preparation": ["신분증"],
      "optimized_yn": true, "optimization_reason": "화요일 병원 가시는 길에 있어서요" } ],
  "pending_visits": [
    { "task_instance_id": "ti_...", "step_progress_id": "pg_...",
      "business_type": "FR-S-FIN-09", "business_name": "대출 상담",
      "receipt_number": null, "description": "예약을 아직 안 잡으셨어요" } ] }
```
⚠️ `pending_visits`가 조회되려면 **`TASK_STEP_PROGRESS` row가 인스턴스 생성 시 전 단계
미리 만들어져 있어야 한다.**

#### `DELETE /reservations/{reservation_id}` 〔대화 응답〕 · `FR-S-FIN-13`
```jsonc
// 202 → 폴링 → "네, 취소했어요."
```
그 예약이 점유한 예약 슬롯 **N칸 전부** `available_count +1` 복원.

실패: `409 RESERVATION_ALREADY_CANCELLED` — 예약이 이미 `cancelled`·`completed` 상태.
★ **복원을 두 번 하지 않으려고 상태를 먼저 확인한다.** 클라이언트는 목록을 재조회한다.

### 6-2. 지점 · 슬롯 〔리소스〕

#### `GET /branches` — 쿼리 `?lat=&lng=&date=YYYY-MM-DD`
```jsonc
// 200
{ "branches": [
    { "org_id": "org_1", "name": "○○지점", "address": "서울 ○○구 ○○로 12",
      "lat": 37.5, "lng": 127.0, "distance_m": 820, "distance_display": "걸어서 10분",
      "available": true, "availability_display": "이 날 예약 가능",
      "business_hours_display": "평일 09:00~16:00" },
    { "org_id": "org_2", "name": "△△지점", "...": "...",
      "available": false, "availability_display": "예약 가능한 시간 없음" } ],
  "distance_origin": "device" }              // "device" | "home"
```
- **거리 기준점은 기기 현재 위치.** 클라이언트가 `lat`/`lng`를 싣고, **위치 권한이 없거나
  거부되면 두 값을 생략** → 서버가 거주지 좌표로 계산하고 `distance_origin: "home"`을 내려보낸다.
  **권한 거부가 기능 실패로 이어지지 않는다.**
- **예약 불가 지점도 목록에서 숨기지 않는다** — "가까운 곳이 있는데 왜 안 보이지"를 막고
  대신 불가임을 명시한다.

> **초안 자동 생성(`FR-C-VISIT-02`)은 여전히 거주지 기준이다** — 사용자가 화면을 보고 있지
> 않은 백그라운드 계산이라 기기 위치를 쓸 수 없다. **두 기준이 다른 것은 의도된 것.**

#### `GET /branches/{org_id}/slots` — 쿼리 `?date=YYYY-MM-DD` (필수)
```jsonc
// 200
{ "org_id": "org_1", "date": "2026-09-15",
  "slots": [
    { "slot_id": "sl_1", "start_time": "09:00", "end_time": "09:30",
      "start_time_display": "오전 9시", "available_count": 2, "available": true },
    { "slot_id": "sl_2", "start_time": "09:30", "end_time": "10:00",
      "start_time_display": "오전 9시 30분", "available_count": 0, "available": false } ] }
```
`available_count: 0`도 반환하되 `available: false` → 클라이언트는 비활성으로 그린다.

---
