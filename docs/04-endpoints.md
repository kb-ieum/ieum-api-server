# 04. 엔드포인트 명세 (49개)


## 0. 읽는 법

- 모든 경로 앞에 **`/api/v1`**.
- `Authorization` · `X-Device-Id` 헤더는 **별도 표시 없으면 필수**.
- **〔대화 응답〕** = `docs/03-api-contract.md` 4절 형태 / **〔리소스〕** = 리소스 JSON.
- 공통 실패 코드(`401 TOKEN_EXPIRED`, `500 INTERNAL_ERROR` 등)는 반복해 적지 않는다.
- `*_display`는 **서버가 만든 표시용 문자열**. 클라이언트는 포맷하지 않는다.

| # | 그룹 | 개수 | 계열 | BE 레인 |
|---|---|---:|---|---|
| 1 | 인증·계정 | 13 | 리소스 | C |
| 2 | 계좌 연동·조회 | 9 | 리소스 | C |
| 3 | **대화** | 3 | 대화 응답 | A |
| 4 | **action 진행** (`/actions/*`) | 5 | 대화 응답 (실패는 `failure_mode`에 따라 동기 4xx) | A(엔드포인트) · C(self-auth/phone) · B(place-search) |
| 5 | 일정 (LIFE) | 4 | 리소스 | B |
| 6 | 예약·지점 (VISIT) | 7 | 혼합 | B |
| 7 | 설정·기타 + 미디어 | 8 | 혼합 | C · A(미디어) |
| | **합계** | **49** | | |

> **엔드포인트 소유 규칙**: 엔드포인트는 **검증 주체가 소유**하고, 대화 응답 생성만
> `TurnResumePort`로 레인 A에 위임한다. 컨트롤러를 최상위 `controller/`에 모으지 않는다.

---

## 1. 인증 · 계정 〔리소스〕 — 레인 C

### 1-1. 가입 전 (`Authorization` 불필요, `X-Device-Id`는 필수)

#### `POST /auth/sms/send` — 인증번호 발송 · `FR-C-AUTH-03`
```jsonc
// 요청
{ "phone_number": "01012345678", "purpose": "signup" }   // signup | login | account_link
// 200
{ "sent_at": "2026-09-06T14:02:11+09:00", "expires_in": 180, "resend_after_sec": 30 }
```
실패: `400 VALIDATION_ERROR`(번호 형식) · `502 UPSTREAM_ERROR`(SOLAPI 실패)

> ⚠️ **OTP는 서버가 만들고 검증한다.** SOLAPI는 문자를 전달하는 채널일 뿐이다.
> 코드 생성 · 3분 보관 · 비교가 전부 우리 서버 몫.

#### `POST /auth/sms/verify` — 인증번호 검증 · `FR-C-AUTH-03`
```jsonc
// 요청
{ "phone_number": "01012345678", "code": "483920", "purpose": "signup" }
// 200
{ "ticket": "tk_...", "expires_in": 300, "account_exists": false }
```
실패: `401 AUTH_FAILED` — **재시도 무제한**

> `ticket`이 필요한 이유: SMS 검증과 가입/로그인이 별개 요청이라 "이 번호는 방금 확인됐다"를
> 이어줄 것이 필요하다. 전화번호를 다시 받으면 검증을 건너뛴 가입이 가능해진다.

#### `POST /auth/signup` — 회원가입 · `FR-S-AUTH-01`
```jsonc
// 요청
{ "ticket": "tk_...", "name": "홍길동",
  "home_address": "경상북도 울진군 울진읍" }
// 201
{ "user_id": "us_...", "access_token": "...", "refresh_token": "...",
  "access_expires_in": 1800, "next_step": "PIN_SETUP" }
```
`home_address`는 `ADDRESS.address_text`로 저장하고 `USER.home_address_id`로 연결한다.
좌표(`lat`, `lng`)는 주소·일정·방문 기능에서 별도로 확정하며 가입 요청에는 포함하지 않는다.

#### `POST /auth/login/sms` — 새 기기 로그인 · `FR-C-AUTH-05`
```jsonc
// 요청 { "ticket": "tk_..." }
// 200
{ "access_token": "...", "refresh_token": "...", "access_expires_in": 1800,
  "next_step": "PIN_SETUP", "account_linked": true }   // false면 S-ACCOUNT-LINK-INTRO
```

### 1-2. credential 등록

#### `POST /auth/credentials/pin` · `FR-C-AUTH-01`
```jsonc
// 요청 { "pin": "1234" }        // 4자리. 서버가 BCrypt 해시로 저장
// 201  { "credential_id": "cr_...", "credential_type": "PIN", "created_at": "..." }
```

#### `POST /auth/credentials/biometric` · `FR-C-AUTH-02`
```jsonc
// 요청 { "public_key": "MFkwEwYHKoZIzj0CAQ...", "algorithm": "ES256" }
// 201  { "credential_id": "cr_...", "credential_type": "BIOMETRIC", "created_at": "..." }
```
원시 생체정보·매칭 결과는 서버로 오지 않는다.

#### `DELETE /auth/credentials/biometric` → `204`

### 1-3. 로그인 · 세션

#### `POST /auth/login/pin` · `FR-C-AUTH-05`
```jsonc
// 요청 { "pin": "1234" }
// 200  { "access_token": "...", "refresh_token": "...", "access_expires_in": 1800,
//        "account_linked": true }
```
실패: `401 AUTH_FAILED` — **횟수 제한 없이 재입력. 계정을 잠그지 않는다.**

#### `POST /auth/login/biometric/challenge`
```jsonc
// 요청 (본문 없음) → 200 { "challenge": "ch_9f2a...", "expires_in": 60 }
```

#### `POST /auth/login/biometric` · `FR-C-AUTH-05`
```jsonc
// 요청 { "challenge": "ch_9f2a...", "signature": "MEUCIQD..." }
// 200 — /auth/login/pin과 동일 본문
```
서버는 challenge를 한 번만 소비하고, 해당 기기에 등록된 공개키로
`SHA256withECDSA` 서명을 검증한다 (`docs/08-scope-and-mocks.md` 참고).

#### `POST /auth/token/refresh`
```jsonc
// 요청 (Authorization 불필요) { "refresh_token": "..." }
// 200  rotation — 새 refresh 발급 + 이전 것 무효화
{ "access_token": "...", "refresh_token": "...", "access_expires_in": 1800 }
```
실패: `401 SESSION_EXPIRED`

#### `POST /auth/logout` · `FR-C-AUTH-07` → `204` (`AUTH_SESSION.revoked_at` 기록)

### 1-4. 민감정보 게이트 재인증

#### `POST /auth/step-up` · `FR-C-AUTH-06`
```jsonc
// 요청 — PIN
{ "method": "PIN", "pin": "1234" }
// 요청 — 생체
{ "method": "BIOMETRIC", "challenge": "ch_...", "signature": "..." }
// 200
{ "verified_at": "2026-09-06T14:07:30+09:00", "valid_for_sec": 300 }
```
서버가 `DEVICE.last_sensitive_auth_at`을 갱신한다. 성공 후 클라이언트는 **원래 요청을 재시도**.

> **`SELF_AUTH`와 분리한 이유**: 게이트 재인증은 대화 맥락이 없어 리소스이고, 업무 단계
> 인증은 다음 문구·신호를 낳으므로 대화 응답이다. 더 중요하게는 **송금 실행이 `SELF_AUTH`
> 안에서 일어나므로**, 한 경로에 두면 "PIN만 확인하려던 요청이 돈을 움직일 수 있는" 계약이 된다.

---

## 2. 계좌 연동 · 조회 〔리소스〕 — 레인 C

### 2-1. 오픈뱅킹 연동 · `FR-S-AUTH-02`

#### `GET /accounts/linkable`
```jsonc
// 200 (해커톤: 목데이터)
{ "accounts": [ { "external_account_id": "ob_acc_1", "bank_name": "국민은행",
                  "account_number_masked": "1234-**-****56", "account_type": "입출금" } ] }
```

#### `POST /accounts/link` — 계좌 등록 + 출금동의
```jsonc
// 요청
{ "ticket": "tk_...",                          // 해커톤: SMS가 CERT_AUTH를 대체
  "external_account_ids": ["ob_acc_1"],
  "consents": { "inquiry": true, "transfer": true } }
// 200
{ "accounts": [ { "account_id": "ac_...", "bank_name": "국민은행",
                  "account_number_masked": "1234-**-****56",
                  "balance": 320000, "balance_display": "320,000원",
                  "is_representative": true } ],
  "consents": [ { "consent_type": "inquiry",  "status": "active", "expires_at": null },
                { "consent_type": "transfer", "status": "active", "expires_at": "2027-09-06T..." } ] }
```
- `inquiry: false` → `400 VALIDATION_ERROR` (계좌 등록 자체가 조회 권한이라 끄는 게 무의미)
- `transfer: false` → 조회만 가능. 송금 시도 시 **대화 응답으로** "보내기가 아직 안 되어 있어요"
- 연동 계좌가 하나뿐이면 자동으로 대표 계좌

#### `POST /accounts/consents/transfer` — 출금동의 재동의 · `FR-S-AUTH-03`
```jsonc
// 요청 { "ticket": "tk_..." }
// 200  { "consent_type": "transfer", "status": "active", "expires_at": "2027-09-06T..." }
```

#### `GET /accounts/consents`
```jsonc
// 200
{ "consents": [ { "consent_type": "inquiry",  "status": "active",  "expires_at": null },
                { "consent_type": "transfer", "status": "expired", "expires_at": "2026-09-01T..." } ] }
```

### 2-2. 조회 — **민감정보 게이트 대상** (5분 초과 시 `401 REAUTH_REQUIRED`)

> 대화 경로로 들어온 조회는 이 에러 대신 **선제 신호**(`next{kind:"state", id:"REAUTH_REQUIRED"}`)를 받는다.

#### `GET /accounts` · `FR-S-FIN-01`
```jsonc
// 200
{ "accounts": [ { "account_id": "ac_...", "bank_name": "국민은행",
                  "account_number_masked": "1234-**-****56",
                  "balance": 320000, "balance_display": "320,000원",
                  "is_representative": true, "transfer_enabled": true } ] }
```
`transfer_enabled` = `ACCOUNT_CONSENT(transfer)`가 active인지 → "보내기가 아직 안 되어 있어요" 판단 근거.

#### `GET /accounts/{account_id}/transactions` · `FR-S-FIN-01`
쿼리: `?from=YYYY-MM-DD&to=YYYY-MM-DD` (기본 최근 30일)
```jsonc
// 200
{ "transactions": [ { "transaction_id": "tx_...", "transaction_type": "입금",
                      "amount": 850000, "amount_display": "+ 850,000원",
                      "counterparty_name": "국민연금공단", "memo": null,
                      "transacted_at": "2026-09-03T09:12:00+09:00",
                      "transacted_at_display": "9월 3일",
                      "balance_after": 320000, "status": "completed" } ] }
```
`status`가 `pending`/`unknown`인 거래도 포함 → 화면에서 "확인 중"으로 표시.

#### `GET /cards` · `FR-S-FIN-02`
```jsonc
// 200
{ "cards": [ { "card_id": "cd_...", "card_company": "KB국민카드", "card_name": "굿데이 카드",
               "card_number_masked": "1234-**-****-5678",
               "this_month_amount": 284300, "this_month_amount_display": "284,300원",
               "payment_due_day": 14 } ] }
```
`this_month_amount`는 **컬럼이 아니라 `CARD_TRANSACTION` 집계 파생값**이다.

#### `GET /cards/{card_id}/transactions` · `FR-S-FIN-02`
```jsonc
// 200
{ "transactions": [ { "card_tx_id": "ct_...", "merchant_name": "○○마트",
                      "amount": 32400, "amount_display": "32,400원",
                      "approved_at": "2026-09-05T11:20:00+09:00", "approved_at_display": "9월 5일" } ] }
```

#### `GET /insurances` · `FR-S-FIN-03`
```jsonc
// 200
{ "policies": [ { "policy_id": "ip_...", "insurer_name": "KB손해보험",
                  "product_name": "실손의료비보험",
                  "premium_amount": 42000, "premium_amount_display": "42,000원",
                  "payment_status": "정상납입",
                  "next_payment_date": "2026-09-25", "next_payment_date_display": "9월 25일" } ] }
```

> 카드·보험은 오픈뱅킹 범위 밖 → 실 서비스는 카드사·보험사 별도 연동 전제. 해커톤은 목데이터.

---

## 3. 대화 〔대화 응답〕 — 레인 A ★ 이 서비스의 심장

### 3-0. 세션을 명시적으로 시작하지 않는다

**`POST /conversations`가 없다.** 클라이언트가 세션을 열지 않고, 첫 메시지를 보낼 때 서버가
유휴 30분 이내의 활성 세션에 붙이거나 새로 만든다.

- 클라이언트는 `session_id`를 **보내지 않는다** (토큰으로 사용자 식별).
- 폴링 경로에도 세션 ID가 없다 — `request_id`가 이미 유일하다.
- 명시적 종료(`/end`)만 세션 ID를 받는다.
- **앱이 재시작돼도 30분 이내면 업무 큐가 그대로 이어진다.**

#### `POST /conversations/messages` — 발화 전송 · `FR-S-CONV-01`
```jsonc
// 요청
{ "text": "딸한테 오만원 보내줘",     // ★ 온디바이스 STT 결과 원문 (정규화 전)
  "stt_meta": {
    "confidence": 0.82,              // OS 인식기 신뢰도. 없으면 null
    "retry_count": 0,                // 이 발화 전까지의 인식 실패 횟수
    "input_method": "voice" } }      // "voice" | "text"
// 202
{ "session_id": "cs_...", "request_id": "rq_...", "poll_after_ms": 500 }
```
- **`text`는 정규화 전 원문.** 금융 도메인 후처리는 서버 몫 — 클라이언트에 두면 사전 갱신
  때마다 앱을 재배포해야 한다.
- **`retry_count`는 클라이언트만 아는 값.** 서버가 오디오를 보지 못하므로 인식 실패 판정이
  클라이언트에 있고, 그 횟수가 `FR-C-CHN-02` 점수의 실시간 신호로 쓰인다.
- `input_method: "text"` = 3회 연속 인식 실패 후 터치 전환 (`NFR-ACC-01`).

#### `GET /conversations/messages/{request_id}` — 폴링
```jsonc
// 200 처리 중
{ "status": "processing" }
// 200 완료
{ "status": "ready",
  "message": "딸 계좌로 5만원 보내드릴까요?",
  "audio_url": "/api/v1/media/tts/8f3a....mp3",
  "next": { "kind": "action", "id": "SELF_AUTH", "data": { /* docs/05-next-data-schemas.md 1절 */ } },
  "context": { "action_progress_id": "ap_..." } }
// 200 응답 생성 실패 (HTTP 200인 점 주의)
{ "status": "failed",
  "message": "죄송해요, 방금 건 잘 이해하지 못했어요. 다시 말씀해 주시겠어요?", "next": null }
```

#### `POST /conversations/{session_id}/end` 〔리소스〕 → `204`
인메모리 세션(업무 대기열·예약 초안·대기 질문) 폐기 + `CONVERSATION_SESSION.ended_at` 기록.

### 3-1. ★ 필드 값이 들어오는 경로는 화면 하나뿐이다

| 경로 | 엔드포인트 | `filled_via` |
|---|---|---|
| 화면 입력 | `PATCH /actions/{action_progress_id}/fields` (3-B절) | `"touch"` |
| 화면 텍스트 입력 (인식 실패 폴백) | 같음 | `"text"` |

★ **발화로 필드 값을 바꾸는 경로는 없다.** action이 열려 있는 동안 마이크는 닫히고
(`voice_confirm` 예외는 아래), 값 수정은 화면에서만 한다. LLM 출력의 `slot_updates`는
**쓰지 않는다.**

**★ 예외 — `voice_confirm` action**: `ACTION_MASTER.voice_confirm = true`인 action
(`LIFE_01_SCHEDULE`·`LIFE_04_SCHEDULE_EDIT`)의 진입 화면에서는 마이크가 열린다. 다만
**예/아니오만 받는다** — 서버는 그 발화를 `is_answer_to_question`으로만 해석한다.

| `is_answer_to_question` | 서버 처리 |
|---|---|
| `true` | 현재 `field_values`로 **그 자리에서 complete** (앱이 `/complete`를 부르지 않는다). 응답에서 `context.action_progress_id`가 빠지고 앱이 화면을 닫는다 |
| `false` | action `abandoned` → 잡담 분기 |
| `null` | 필드도 큐도 건드리지 않고 같은 action을 다시 내려보낸다. `task_candidates`는 무시 |

값 수정은 이 화면에서도 `PATCH .../fields`뿐이다.

---

## 3-B. action 진행 — ★ 통합 엔드포인트

`next{kind:"action"}`을 받은 앱이 쓰는 **유일한 경로**다. 업무 단계든 게이트든 같다.
게이트별 전용 결과 엔드포인트는 **없다** — 게이트와 업무 단계가 "값 채워 제출하고
성공/실패 받기"로 같은 동작이라 경로를 나눌 근거가 없다.

### `GET /actions/{action_progress_id}` 〔리소스〕

현재 action의 상태. **앱 재시작·화면 재진입 시 프리필을 복원하는 경로다.**

```jsonc
200 {
  "action_progress_id": "ap_...", "action_id": "FIN_04_TRANSFER",
  "label": "송금", "status": "pending",
  "fields": [ /* docs/05-next-data-schemas.md 1절과 동일한 fields 배열 */ ],
  "submit_label": "이대로 보내기"
}
```

★ `fields`가 `next{kind:"action"}`의 것과 **완전히 같은 스키마**다 — 대화 응답으로 올 때와
직접 조회할 때 형태가 다르면 앱이 두 가지를 다루게 된다.

### `PATCH /actions/{action_progress_id}/fields` 〔리소스〕

값 갱신. **부분 갱신이다** — 보낸 키만 바뀐다.

```jsonc
요청  { "amount": 30000 }
200   { "fields": [ /* 갱신된 전체 배열 */ ], "all_required_filled": false }
```

- 서버가 값을 **검증하고 `display`를 만들어 돌려준다.** 앱은 콤마를 찍지 않는다 (1-1절).
- `filled_via`는 **서버가 판정한다** — 이 경로면 `"touch"`,
  `POST /conversations/messages`면 `"voice"`/`"text"`.
- `ACTION_MASTER.field_schema[].persist == false`인 필드(PIN·OTP)는 **저장하지 않는다.**
  검증에만 쓰고 버린다.

| 에러 | 언제 |
|---|---|
| `400 VALIDATION_ERROR` | 타입 불일치·범위 위반 |
| `409 ACTION_ALREADY_COMPLETED` | 완료된 action 수정 시도 |

⚠️ **잔액 부족·출금동의 없음은 여기서 에러가 아니다.** `complete` 시점에 대화 응답으로
답한다 (6-1절). 필드 갱신은 "값이 형식에 맞는가"만 본다.

### `POST /actions/{action_progress_id}/complete` ★

**확정적 실행 의사 확인 지점.** `docs/09-policies.md` 1-2절의 "실행 전 확인"이 여기서 걸린다.

```jsonc
요청  { }                                  // persist:false 필드는 여기서만 전달
      { "secret": "1234" }                 // SELF_AUTH의 PIN — 저장되지 않는다
```

**응답 계열은 `ACTION_MASTER.failure_mode`가 결정한다** — 같은 엔드포인트라도 `action_id`가
정해지면 형태가 하나로 고정되므로 *"같은 엔드포인트가 상황에 따라 형태를 바꾸지 않는다"*
(3절)를 지킨다.

| `failure_mode` | 해당 action | 실패 시 | 성공 시 |
|---|---|---|---|
| `sync_4xx` | `SELF_AUTH` · `PHONE_VERIFY` | **동기 401 `AUTH_FAILED`** — 재시도 무제한 | 202 + 폴링 |
| `envelope` | 업무 단계 전부 · `PLACE_SEARCH` | **대화 응답** (잔액 부족 등) | 202 + 폴링 |

```
202 { "request_id": "rq_...", "poll_after_ms": 500 }
  → 폴링 → 다음 action 또는 state 또는 next:null
```

★ **인증이 없는 업무에도 이 지점이 존재한다.** `FR-S-FIN-11/12/13`, `FR-S-LIFE-01/04`는
게이트가 없어 이전 구조에서는 실행 전 확인이 **구조적으로 발동하지 못했다.** `complete`가
그 구멍을 메운다.

| 에러 | 언제 |
|---|---|
| `400 FIELDS_INCOMPLETE` | 필수 필드가 덜 참. `detail`에 빈 키 목록 |
| `409 ACTION_ALREADY_COMPLETED` | 재제출 → 무시하고 현재 상태 재조회 |

---

### `POST /actions/{action_progress_id}/help` — 도움 요청 ★ LLM을 태우지 않는다

`NFR-ACC-03`(상시 도움 요청 인식)을 **업무 진행 구간에서** 담당한다. 그 구간에는 마이크가
닫혀 있으므로(프론트엔드 구현 명세) 화면의 **"잘 모르겠어요" 버튼**이 이 경로를 탄다.

```jsonc
요청  { }                                  // 본문 없음 — 의도가 이미 확정돼 있다

202   { "request_id": "rq_...", "poll_after_ms": 500 }
  → 폴링 → {
      "message": "천천히 하셔도 괜찮아요. 송금을 하는 중이었고, 보낼 금액만 알려주시면 돼요.",
      "audio_url": "...",
      "next": { /* ★ 지금 하던 그 action을 그대로 다시 */ },
      "context": { "action_progress_id": "ap_..." }   // 변하지 않는다
    }
```

★ **LLM 호출이 없다.** 버튼이 의도를 확정했으므로 파싱할 것이 없고, 문구는 고정 템플릿이다.
두 슬롯은 서버가 이미 들고 있는 값에서 나온다:

| 템플릿 슬롯 | 출처 |
|---|---|
| `{지금 하던 일}` | `ACTION_MASTER.label` |
| `{지금 필요한 것}` | `ACTION_PROGRESS.field_values`에서 미충족 필드의 `label` |

★ **진행 상태를 바꾸지 않는다.** `ACTION_PROGRESS.status`는 `pending` 그대로고, 응답의
`next`는 **같은 action을 다시 내려보내는 것**이다. 되돌아가지도 새로 생기지도 않는다.

**CHN-02**: 도움 요청 **−8**을 세션 신호에 누적한다. 발화 판정과 달리 **분류 오류가 없어**
신호가 정확하다.

**대화 이력**: assistant 메시지 1건만 남긴다 — `trigger: "help_request"`, `turn_seq`는
**직전 턴과 같다**. ★ **user 메시지를 만들지 않는다** — 버튼 탭은 발화가 아니므로
가짜 발화 row를 만들지 않는다는 원칙을 그대로 따른다.

| 에러 | 언제 |
|---|---|
| `409 ACTION_ALREADY_COMPLETED` | 이미 끝난 action |

---

## 4. (통합됨) 게이트 결과 반환 → 3-B절

게이트(`SELF_AUTH`·`PHONE_VERIFY`·`PLACE_SEARCH`)에 **전용 결과 엔드포인트가 없다.**
전부 `POST /actions/{action_progress_id}/complete` 하나를 쓴다.

실패 응답 계열의 차이(동기 4xx / 대화 응답)는 `ACTION_MASTER.failure_mode`가 담당한다 —
3-B절 참고.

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

## 7. 설정 · 기타 〔리소스〕 — 레인 C

#### `GET /favorites` · `FR-S-FIN-11`
```jsonc
// 200
{ "favorites": [ { "favorite_id": "fv_...", "alias": "딸", "bank_name": "국민은행",
                   "account_number_masked": "1234-**-****78",
                   "holder_name": "홍○○", "created_at": "..." } ] }
```

#### `POST /favorites` · `FR-S-FIN-11`
```jsonc
// 요청 { "alias": "딸", "bank_code": "004", "account_number": "123456789012" }
// 201  { "favorite_id": "fv_...", "alias": "딸", "holder_name": "홍○○", ... }
```
⚠️ 서버가 **계좌실명조회로 예금주명을 확인한 뒤** 저장한다 — 이후 송금에서 이 별칭이
재확인 없이 쓰이므로 등록 시점에 확인해야 한다.
실패: `404 NOT_FOUND`(없는 계좌) · `409 FAVORITE_ALIAS_DUPLICATE`(별칭 중복)

#### `DELETE /favorites/{favorite_id}` → `204`

#### `GET /autotransfers` · `FR-S-FIN-06`
```jsonc
// 200
{ "rules": [ { "rule_id": "at_...", "target_org": "한국전력",
               "amount": 42000, "amount_display": "42,000원",
               "cycle": "매월 25일", "status": "active", "created_at": "..." } ] }
```

#### `DELETE /autotransfers/{rule_id}` 〔대화 응답〕 · `FR-S-FIN-06`
```jsonc
// 요청 { "progress_id": "pg_..." }     // SELF_AUTH를 거쳐 받은 값
// 202 → 폴링 → "한국전력 자동이체 해지했어요."
```
> **등록·변경 전용 API가 없다** — `FIN_06_AUTOPAY` 필드를 채우고 `/actions/{id}/complete` 안에서
> `AUTOTRANSFER_RULE`이 만들어진다. **해지만** 목록 화면에서 직접 하므로 엔드포인트를 둔다.

#### `PUT /accounts/representative` · `FR-S-FIN-12`
```jsonc
// 요청 { "account_id": "ac_..." } → 200 { "account_id": "ac_...", "is_representative": true }
```

#### `POST /devices/fcm-token` · `FR-S-LIFE-02`
```jsonc
// 요청 { "fcm_token": "..." } → 204     // X-Device-Id 기준으로 DEVICE.fcm_token 갱신
```

### 7-1. 미디어
#### `GET /media/tts/{audio_id}.mp3`
`Authorization` 필요. 30분 후 삭제, 만료 시 `404` → 클라이언트는 `message`만 표시하고 대화 계속.

### 7-2. 서버 → 클라이언트 푸시 (FCM) — API가 아니라 페이로드 계약
```jsonc
// schedule_reminder — 일정 알림
{ "type": "schedule_reminder", "schedule_id": "sc_...", "title": "병원",
  "body": "내일 병원 가시는 날이에요" }        // 탭 → S-SCHEDULE-DETAIL (/schedules/:id)

// transfer_resolved — unknown이던 거래가 확정됨
{ "type": "transfer_resolved", "transaction_id": "tx_...", "status": "completed",
  "body": "아까 보내신 5만원, 잘 전달됐어요" }  // 탭 → S-HOME-SENIOR (/)
```
`transfer_resolved`가 **폴링으로 끝나지 않는 유일한 흐름**이다.

---

## 8. 화면 ↔ 엔드포인트 대응 (21개 전부, 누락 없음)

| 화면 | 호출 |
|---|---|
| `S-LOGIN` | `/auth/login/pin`, `/auth/login/biometric/*`, `/auth/sms/send` |
| `S-SMS-VERIFY` | `/auth/sms/send`, `/auth/sms/verify` → `/auth/signup` 또는 `/auth/login/sms` |
| `S-PIN-SETUP` | `/auth/credentials/pin`, `/auth/credentials/biometric` |
| `S-HOME-SENIOR` | `/schedules`, `/reservations` (대화는 첫 발화 시 자동 시작) |
| `S-ACCOUNT-LINK-INTRO` | (화면 전용) |
| `S-ACCOUNT-LIST` | `/accounts/linkable`, `/accounts/link` |
| `S-REAUTH-NOTICE` | `/accounts/consents/transfer` |
| `S-SENSITIVE-REAUTH` | `/auth/step-up` |
| `S-SETTINGS` | (하위 화면 진입만) |
| `S-LOGOUT-CONFIRM` | `/auth/logout` |
| `S-INQUIRY-RESULT` | 대화 응답의 `next.data` — 또는 `/accounts`·`/cards`·`/insurances` 직접 |
| `S-FAVORITE-MANAGE` | `/favorites` (GET/POST/DELETE) |
| `S-EXEC-CONFIRM` | `/actions/{id}/complete` |
| `S-VISIT-PACKAGE` | 대화 응답의 `next.data` |
| `S-RESERVATION-DETAIL` | `/reservations/draft` (GET/PATCH), `/reservations` (POST) |
| `S-BRANCH-SELECT` | `/branches?lat=&lng=`, `/actions/{id}/complete` |
| `S-SLOT-SELECT` | `/branches/{org_id}/slots` |
| `S-RESERVATION-LIST` | `/reservations`, `DELETE /reservations/{id}` |
| `S-SCHEDULE-LIST` | `/schedules` |
| `S-SCHEDULE-DETAIL` | `/schedules/{id}` (GET/PATCH/DELETE) |
| `S-CHANNEL-SWITCH-SUGGEST` | 대화 응답의 `next.data` — **선택 결과는 `/conversations/messages`** |

> `S-CHANNEL-SWITCH-SUGGEST`에 전용 엔드포인트를 두지 않는 이유: 버튼 탭도 사용자의 응답이고,
> "그래, 그게 낫겠다"라는 음성 응답과 **같은 처리를 타야 한다.**
