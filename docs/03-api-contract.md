# 03. API 공통 계약

> **FE·BE가 이 문서에서 어긋나면 통합이 깨진다.** Day 0에 양쪽이 같이 읽는다.

## 1. 기본 규약

| 항목 | 값 |
|---|---|
| Base path | `/api/v1` |
| 프로토콜 | HTTPS (해커톤: nginx 종단) |
| 인코딩 | UTF-8, `Content-Type: application/json` |
| 시각 | **ISO 8601 + 오프셋** — `2026-09-16T15:30:00+09:00`. 서버 저장은 UTC, 표현은 KST |
| 금액 | **정수(원)** — `50000`. 문자열·소수 금지 |
| 식별자 | 문자열. 클라이언트는 형식을 가정하지 않는다 (ULID/UUID 서버 재량) |
| 목록 | **전량 반환. 페이지네이션 없음** (`?limit` 두지 않음) |

**버전을 경로에 두는 이유**: 시연 기기의 앱을 재빌드하지 않고 서버만 되돌릴 수 있어야 한다.

### 1-1. 표시용 문자열은 **서버가** 만든다 ★

```
amount: 50000                 ← 계산·검증용 (정수)
amount_display: "50,000원"    ← 화면·음성용 (서버 생성)
```

**클라이언트는 금액·날짜·거리를 포맷하지 않는다.** 앱에 콤마 찍는 코드가 생기는 순간
TTS가 말하는 값과 화면 값이 갈라진다. `*_display` 필드가 붙은 값은 그대로 그린다.

거리도 마찬가지 — 서버가 `"걸어서 10분"`을 만든다. `"820m"`보다 시니어에게 판단 기준이 된다.

---

## 2. 인증

### 2-1. 헤더

| 헤더 | 필수 | 설명 |
|---|---|---|
| `Authorization: Bearer <access_token>` | 로그인 후 전부 | `AUTH_SESSION` 발급 토큰 |
| `X-Device-Id` | **항상** (가입 전 포함) | `DEVICE.device_id`. 민감정보 게이트와 생체 credential이 기기 단위 |
| `X-Request-Id` | 선택 | 클라이언트 생성 추적 ID. **멱등성과 무관** |

`X-Device-Id`가 없거나 그 사용자의 기기가 아니면 → `401 DEVICE_NOT_REGISTERED`.

### 2-2. 토큰

| 토큰 | 수명 | 만료 시 |
|---|---|---|
| Access Token | 30분 | `401 TOKEN_EXPIRED` → 갱신 후 원 요청 재시도 |
| Refresh Token | 14일 | `401 SESSION_EXPIRED` → `S-LOGIN` |

`POST /auth/token/refresh`에서 **rotation** — 새 refresh 발급 + 이전 것 무효화
(`AUTH_SESSION.revoked_at`).

> 앱 로그인 세션(14일)과 오픈뱅킹 출금동의 유효기간(최장 1년, `FR-S-AUTH-03`)은 **별개**다.

### 2-3. 세 가지 "인증" — 서로를 대체하지 않는다 ★

| 무엇 | API에서 보이는 방식 | 검증 주체 |
|---|---|---|
| **로그인 세션** (`FR-C-AUTH-05`) | `Authorization` 헤더 | Spring Security JWT 필터 |
| **민감정보 게이트** (5분, `FR-C-AUTH-06`) | 조회 API가 `401 REAUTH_REQUIRED` / 대화 경로는 **선제 신호** | 각 핸들러가 직접 |
| **업무 단계 인증** (`SELF_AUTH` 등) | 대화 응답의 `next`로 요구 → `POST /actions/{action_progress_id}/complete`로 결과 반환 | 각 핸들러가 직접 |

로그인이 살아 있어도 게이트는 따로 걸리고, 게이트를 막 통과했어도 송금은 `SELF_AUTH`를
**다시** 요구한다 (실행형은 게이트를 재사용하지 않는다).

---

## 3. 응답은 두 계열이다 — 엔드포인트마다 **고정**

| 계열 | 쓰는 곳 | 본문 |
|---|---|---|
| **〔대화 응답〕** | 대화 턴, `action` 완료 결과, 예약 확정/취소, 자동이체 해지 | 4절 형태 |
| **〔리소스〕** | 목록·상세 조회, 설정 변경, 인증 | 리소스 JSON 그대로 |

**같은 엔드포인트가 상황에 따라 형태를 바꾸지 않는다.**

---

## 4. 대화 응답 (Conversation Envelope)

```jsonc
{
  "message": "딸 계좌로 5만원 보내드릴까요?",   // TTS·말풍선 공용. 항상 존재
  "audio_url": "/api/v1/media/tts/8f3a....mp3", // null 가능 (8절)
  "next": {
    "kind": "action",                           // "action" | "state"
    "id": "FIN_04_TRANSFER",                    // ACTION_MASTER.action_id 또는 상태 코드
    "data": { /* id가 스키마를 결정 — docs/05-next-data-schemas.md */ }
  },
  "context": {                                  // 업무 진행 중일 때만
    "action_progress_id": "ap_..."              // ★ 유일한 진행 식별자. 되돌려줄 값
  }
}
```

- **`next: null`** — 더 진행할 것이 없다(업무 완료 또는 잡담).
- **`kind: "action"`** — `id`는 **`ACTION_MASTER.action_id`**. 앱이 그 action에 대응하는
  화면/위젯을 열고, `data.fields`를 채워 제출한다. 업무 단계(`FIN_04_TRANSFER`)와
  게이트(`SELF_AUTH`)가 **같은 형태**다.
- **`kind: "state"`** — `id`는 **업무 진행 상태 코드**. 돌려줄 것이 없는 통지·표시다.
- **`message`는 항상 있다.** 화면만 바뀌고 할 말이 없어도 빈 문자열이 아니라 실제 문구를
  담는다 — 음성이 기본인 서비스에서 침묵은 고장으로 읽힌다.

### 4-0. ★ `kind`는 둘뿐이다 — 돌려줄 것이 있느냐 없느냐

| `kind` | 앱이 하는 일 | 서버로 돌려주는 것 | `id`의 정체 |
|---|---|---|---|
| `action` | 열고 → 값 채우고 → 제출 | **있음** (`/actions/{id}/complete`) | `ACTION_MASTER.action_id` |
| `state` | 보여주고, 선택지가 있으면 고르게 | **없음** | 상태 코드 |

`state`의 코드: `INQUIRY_COMPLETED` · `REAUTH_REQUIRED` · `CHANNEL_SWITCH_SUGGESTED` ·
`VISIT_REQUIRED` · `RESERVATION_DRAFT_READY`.

★ **화면 ID는 어디에도 나오지 않는다.** 서버는 무엇을 해야 하는지를 말하고, 그것을 어느
화면으로 여느냐는 앱이 정한다.

★ **게이트와 업무 단계를 나누지 않는 이유**: 클라이언트 입장에서 `SELF_AUTH`(PIN 넣고 제출)와
`FIN_04_TRANSFER`(수취인·금액 넣고 제출)는 **같은 동작**이다. 나누면 앱에 거의 같은 코드가
두 벌 생기고, 서버에는 레지스트리와 페이로드 저장소가 두 벌 생긴다.

`REAUTH_REQUIRED`가 에러 코드(6절 `401 REAUTH_REQUIRED`)와 **같은 이름인 것은 의도적이다** —
같은 조건이므로 같은 이름을 쓴다. 리소스 경로는 에러로, 대화 경로는 선제 신호로 나갈 뿐이다.

### 4-0-1. `context`는 식별자 하나뿐이다

```jsonc
"context": { "action_progress_id": "ap_..." }
```

필드 값이 `ACTION_PROGRESS.field_values`로 영속화되면서 서버가 `action_progress_id` 하나로
`task_instance_id`·`step_id`·`progress_id`를 전부 조회할 수 있게 됐다. 그래서
**클라이언트가 단계 구조를 알 이유가 없다** — 식별자를 하나만 내려보낸다.

⚠️ **멱등성은 그대로다.** `TRANSACTION.idempotency_key`는 여전히
`TASK_STEP_PROGRESS.progress_id`이고, 서버가 `action_progress_id`에서 매핑한다. 클라이언트는
**서버가 준 것을 되돌려준다**는 규칙만 지키면 된다 (7절).

### 4-1. 표시값은 `[{label, value}]` **배열** ★

```json
"display": [
  { "label": "받는 분",      "value": "딸 (홍○○)" },
  { "label": "보낼 금액",    "value": "50,000원" },
  { "label": "보낸 뒤 잔액", "value": "270,000원" }
]
```

객체가 아니라 배열인 이유:
1. API 계약에 **한글 키가 생기지 않는다** (내부 슬롯명은 한국어 그대로 유지하되, 경계에서만 배열로)
2. **표시 순서가 계약에 포함된다** — 받는 분이 금액 위에 오는 건 우연이 아니다.
   금액을 먼저 읽으면 누구에게 보내는지 확인이 뒤로 밀린다.

`value`는 **이미 서버가 포맷한 문자열**이다.

### 4-2. 대화 응답이 담지 **않는** 것

**클라이언트 내부 이동은 `next`의 대상이 아니다.**
`S-RESERVATION-DETAIL` → `S-BRANCH-SELECT` / `S-SLOT-SELECT`는 서버 왕복 없이 앱 안에서
일어난다. 설정·목록류 화면 전체도 마찬가지. **서버가 지시하는 전환만** 대화 응답에 실린다.

---

## 5. 비동기 처리와 폴링

```
POST /api/v1/conversations/messages          ← session_id를 보내지 않는다
  → 202 { "session_id": "cs_...", "request_id": "rq_...", "poll_after_ms": 500 }

GET  /api/v1/conversations/messages/{request_id}
  → 200 { "status": "processing" }
  → 200 { "status": "ready",  ...4절의 대화 응답 }
  → 200 { "status": "failed", "message": "죄송해요, 방금 건...", "next": null }
```

| 항목 | 값 |
|---|---|
| 폴링 주기 | 500ms — **서버가 `poll_after_ms`로 지정** (앱 재빌드 없이 바꾸려고) |
| 최대 대기 | 30초. 초과 시 클라이언트가 중단하고 재시도 안내 |
| 대기 피드백 시작 | 1.5초 (`NFR-PERF-02`) |

- ⚠️ **`status: "failed"`도 HTTP 200이다.** 응답 생성에 실패해도 사용자에게 할 말이 있고
  그 문구가 본문에 들어 있다. HTTP 5xx는 "할 말조차 못 만든" 경우에만.
- **폴링으로 끝나지 않는 흐름이 하나 있다** — 송금 결과가 `unknown`일 때. 확정은 FCM으로 온다.

---

## 6. 에러

### 6-1. 원칙 — 대화로 답할 수 있으면 에러가 아니다 ★

| 상황 | 표현 |
|---|---|
| 잔액 부족 · 한도 초과 · 출금동의 없음 · 수취인 못 찾음 | **대화 응답** (`message` + 다음 행동 `next`) |
| 인증 실패 · 권한 없음 · 요청 형식 오류 · 서버 오류 | **HTTP 에러** |

잔액 부족은 오류가 아니라 **대화의 한 갈래**다. 문구가 이미 정해져 있는데
(`docs/backend/04-conversation-pipeline.md` 5-2절) 클라이언트가 코드로 분기해 만들면 문구가 두 곳으로 흩어진다.

### 6-2. 형식

```json
{ "error": { "code": "REAUTH_REQUIRED",
             "message": "sensitive auth gate expired (last: 2026-09-06T14:02:11+09:00)",
             "detail": null } }
```

⚠️ **`error.message`는 개발자용이다.** 사용자에게 그대로 보여주지 않는다. 클라이언트는
자기 쪽 일반 문구("잠시 후 다시 해볼까요?")를 쓴다.

> BE: Spring Security의 기본 401도 이 형식으로 맞춰야 한다 (`AuthenticationEntryPoint` 등록).
> 안 하면 인증 실패만 응답 모양이 달라진다.

### 6-3. 코드 목록

| HTTP | code | 언제 | 클라이언트 처리 |
|---|---|---|---|
| 400 | `VALIDATION_ERROR` | 필수 필드 누락·형식 오류 | 버그. 일반 오류 문구 |
| 400 | `FIELDS_INCOMPLETE` | `POST /actions/{id}/complete` 호출 시 **필수 필드가 덜 참**. `detail`에 빈 키 목록 | **빈 필드로 포커스** |
| 401 | `TOKEN_EXPIRED` | Access Token 만료 | **갱신 후 원 요청 자동 재시도** (인터셉터) |
| 401 | `SESSION_EXPIRED` | Refresh까지 만료 | `S-LOGIN` |
| 401 | `REAUTH_REQUIRED` | 민감정보 게이트 5분 초과 | **`S-SENSITIVE-REAUTH` → 성공 후 원 요청 자동 재시도** (인터셉터) |
| 401 | `DEVICE_NOT_REGISTERED` | `X-Device-Id` 누락/불일치 | `S-LOGIN` |
| 401 | `AUTH_FAILED` | PIN·생체·OTP 검증 실패 | **재입력. 횟수 제한 없음** — 계정을 잠그지 않고 클라이언트도 세지 않는다 |
| 403 | `CONSENT_REQUIRED` | **계좌 등록 자체가 없음** | `S-ACCOUNT-LINK-INTRO` |
| 404 | `NOT_FOUND` | 리소스 없음 (초안 없음 포함) | 일반 오류 문구 |
| 409 | `SLOT_UNAVAILABLE` | 예약 확정 순간 슬롯 만석 | 초안 재조회 후 `S-RESERVATION-DETAIL` 재표시 |
| 409 | `ACTION_ALREADY_COMPLETED` | **완료된 action**에 결과를 또 보냄(수정·재제출·도움 요청) | 무시하고 현재 상태 재조회 |
| 409 | `RESERVATION_ALREADY_CANCELLED` | 예약이 이미 취소·완료 상태 | 목록 재조회 |
| 409 | `FAVORITE_ALIAS_DUPLICATE` | `POST /favorites` 별칭 중복 | 다른 별칭 입력 안내 |
| 502 | `UPSTREAM_ERROR` | OpenAI·Typecast·SOLAPI 호출 실패 | 일반 오류 문구 |
| 504 | `UPSTREAM_TIMEOUT` | 위의 타임아웃 | 일반 오류 문구 |
| 500 | `INTERNAL_ERROR` | 그 외 | 일반 오류 문구 |

> **출금동의 없음/만료는 이 표에 없다.** 6-1에 따라 대화 응답으로 처리한다
> ("이 계좌는 보내기가 아직 안 되어 있어요. 지금 설정할까요?").
> `CONSENT_REQUIRED`(403)는 **계좌 등록 자체가 없어** 대화를 이어갈 수 없을 때만.

---

## 7. 멱등성 ★

돈이 움직이는 요청과 예약 확정은 **`progress_id`를 멱등성 키로 요청 본문에 싣는다.**

- 값의 출처: 대화 응답의 `context.action_progress_id`. **클라이언트가 만들지 않고, 서버가 준 것을 되돌려준다.**
- 서버가 이것을 `TASK_STEP_PROGRESS.progress_id`로 매핑해 `TRANSACTION.idempotency_key`에 쓴다 — **클라이언트는 단계 구조를 몰라도 된다.**
- 서버는 실행 직전 `TRANSACTION`을 `status=pending`으로 insert하고 `idempotency_key`에
  **unique 제약**을 건다.

같은 키로 재요청이 오면:

| 기존 `TRANSACTION.status` | 처리 |
|---|---|
| `completed` | 실행하지 않고 **그 결과로 대화 응답 재생성** |
| `pending` / `unknown` | 실행하지 않고 조회로 확인 → 대기 문구 |
| `failed` | **새 단계로 재시작.** 같은 키로 다시 시도하지 않는다 |

**클라이언트가 키를 들고 있어야 하는 이유**: 세션이 인메모리라, 서버가 "현재 대기 단계"에서
유도하는 방식은 앱 재시작을 견디지 못한다.

---

## 8. TTS 오디오 전달

| 항목 | 결정 |
|---|---|
| 전달 방식 | **URL 참조** (base64 인라인 아님) |
| 경로 | `GET /api/v1/media/tts/{audio_id}.mp3` |
| 인증 | **`Authorization` 헤더 필요** — 대화 내용이 담겨 있어 공개 URL로 두지 않는다 |
| 포맷 | MP3 |
| 저장 | 해커톤: 앱 컨테이너 로컬 파일시스템 (인스턴스 1개 고정 전제) |
| 수명 | **30분** 후 삭제. 만료 시 `404` |
| 실패 시 | `audio_url: null` → 클라이언트는 `message`만 말풍선으로 표시하고 **대화를 계속한다** |

⚠️ FE 주의: 오디오 URL이 `Authorization`을 요구하므로 **헤더를 지원하는 플레이어**가
필수다 (`just_audio`). 이게 라이브러리 선택의 이유다.

---

## 9. 아직 정하지 않은 것 (🔲 — 지어내지 말 것)

- 🔲 **Rate limit** — 근거로 삼을 `NFR-SEC` 도메인이 없다. 해커톤 범위에서 두지 않는다.
- 🔲 **감사 로그** — API 표면에 나타나지 않아 구현을 막지 않는다.
- 🔲 `display`의 최대 항목 수 — 큰 글씨로 4~5개가 한계. 지금은 서버가 적당히 자른다.
- 🔲 `S-INQUIRY-RESULT`의 `sub_items` 깊이 — 지금은 2단까지만.
- 🔲 위치 권한 동의 문구 (실 서비스 전환 시)
