# 05. 대화 응답 `next.data` 스키마

> FE는 이 문서로 화면을 그리고, BE는 이 문서로 응답을 만든다. **fixture의 원본이기도 하다.**

```jsonc
"next": { "kind": "action" | "state", "id": "...", "data": { ... } }
                                                                ↑ 이 문서
```

| `kind` | `id` | 돌려줄 것 | `data` 스키마 |
|---|---|---|---|
| `action` | `ACTION_MASTER.action_id` | **있음** | 1절 |
| `state` | 업무 진행 상태 코드 | 없음 | 2절 |

★ **업무 단계와 게이트를 나누지 않는다.** 클라이언트 입장에서 `SELF_AUTH`와
`FIN_04_TRANSFER`는 같은 동작이다 — 열고, 값 채우고, 제출하고, 성공/실패를 받는다.

★ **화면 ID는 어디에도 나오지 않는다.** 서버는 무엇을 해야 하는지를 말하고, 그것을 어느
화면으로 여느냐는 앱이 정한다.

**표시값은 전부 `[{label, value}]` 배열이다.** 순서가 계약에 포함되고, `value`는 **이미
서버가 포맷한 문자열**이다. 클라이언트는 그대로 그린다.

---

## 1. `kind: "action"` — 열고 · 채우고 · 제출한다

업무 단계든 게이트든 **같은 형태**다. 앱은 `id`에 대응하는 화면/위젯을 열고 `fields`를 채워
`POST /actions/{action_progress_id}/complete`로 제출한다.

```jsonc
{
  "kind": "action", "id": "FIN_04_TRANSFER",
  "data": {
    "label": "송금",
    "voice_confirm": false,                        // ★ ACTION_MASTER.voice_confirm 그대로
    "fields": [
      { "key": "recipient", "label": "받는 분", "type": "ref",
        "value": "acc_88", "display": "딸 (홍○○)", "required": true, "filled_via": "touch" },
      { "key": "amount",    "label": "보낼 금액", "type": "money",
        "value": null,     "display": null,        "required": true, "filled_via": null }
    ],
    "submit_label": "이대로 보내기"
  }
}
```

게이트도 같다 — `id`와 `fields`만 다르다:

```jsonc
{
  "kind": "action", "id": "SELF_AUTH",
  "data": {
    "label": "본인 확인",
    "summary": [                                   // 확인시켜 줄 값 (읽기 전용)
      { "label": "받는 분",      "value": "딸 (홍○○)" },
      { "label": "보낼 금액",    "value": "50,000원" },
      { "label": "보낸 뒤 잔액", "value": "270,000원" }
    ],
    "fields": [
      { "key": "method", "label": "인증 방법", "type": "enum",
        "options": ["BIOMETRIC", "PIN"],           // 이 기기에 등록된 수단. 앞이 우선
        "value": null, "required": true },
      { "key": "secret", "label": "", "type": "secret",
        "value": null, "required": true }          // ★ 저장되지 않는다 (persist:false)
    ],
    "submit_label": "네, 보낼게요",
    "cancel_label": "아니요"
  }
}
```

### 1-1. `fields` 배열이 이 구조의 핵심이다

- **순서가 화면 순서다.** 받는 분이 금액보다 위에 오는 것은 계약이다 — 금액을 먼저 읽으면
  누구에게 보내는지 확인이 뒤로 밀린다.
- **빈 필드도 반드시 포함된다** (`value: null`). 골격이 항상 완전하므로 **앱은 스키마를
  복제하지 않고도 "무엇이 필요한지"를 이 응답만 보고 안다.**
- `display`는 서버가 포맷한 문자열, `value`는 원값. 화면은 `display`를 그리고 갱신 요청에는
  `value`를 싣는다.
- **필드 키는 영문**이다. 카탈로그의 단일 출처는 `docs/06-domain-rules.md` 2-1절.
- `summary`는 **읽기 전용 표시값**이다(`[{label,value}]`). `PLACE_SEARCH`의 후보 목록처럼
  서버가 만들어 내려보내는 데이터도 여기 실린다.

### 1-2. `type` — 입력 위젯을 고르는 근거

| `type` | 값 | 위젯 | 난이도 |
|---|---|---|---:|
| `money` | 정수(원) | 큰 숫자 패드 | 1 |
| `ref` | 엔티티 ID | 즐겨찾기·계좌 목록 | 1 |
| `account_no` | 숫자 문자열 | 숫자 패드 (★ 음성 부적합) | 1 |
| `text` | 문자열 | 텍스트 | 1 |
| `date` / `time` / `datetime` | ISO 8601 | 달력 · 시각 선택 | 1 |
| `enum` | 문자열 | 선택지 (`options` 동봉) | 1 |
| `place` | 문자열 + 좌표 | 장소 확정 | 2 |
| `choice` | 엔티티 ID | 후보 목록에서 선택 (`PLACE_SEARCH` action이 후보를 만든다) | 3 |
| `secret` | — | PIN 패드 / OS 생체 프롬프트 | — |

★ **`type`은 값의 성격을 말하는 것이지 화면을 지시하는 게 아니다.** 난이도 열은 CHN-01
계산에 쓰인다 (`docs/07-constants.md` 1절).

⚠️ **`secret`은 `value`를 응답에 담지 않고 저장하지도 않는다.** `complete` 요청에만 실려
검증되고 버려진다.

### 1-3. 채우고 제출하는 경로

```
PATCH /actions/{action_progress_id}/fields   { "amount": 30000 }   〔리소스〕
POST  /actions/{action_progress_id}/complete { }                   → 202 + 폴링
```

★ **`complete`가 "확정적 실행 의사 확인" 지점이다** (`docs/09-policies.md` 1-2절). 게이트가 없는
업무(`FIN-11/12/13`, `LIFE-01/04`)에도 존재하므로 **실행 전 확인 원칙이 모든 업무에서
발동한다.**

⚠️ **값을 바꾸는 경로는 화면(`PATCH .../fields`) 하나뿐이다.** action이 열려 있는 동안
마이크는 닫히고, 발화로 필드를 갱신하지 않는다.

### 1-3-1. ★ `voice_confirm` — 마이크가 열리는 유일한 업무 화면

`data.voice_confirm`은 `ACTION_MASTER.voice_confirm` 값을 **그대로** 실어 보낸다.
클라이언트는 이 값을 라우트 테이블에 하드코딩하지 않는다 — 단일 출처는 레지스트리다.

| `data.voice_confirm` | 앱 | 서버 |
|---|---|---|
| `false` (FIN 도메인 action 전부, 게이트 전부) | 진입 화면에서 **마이크 닫힘**. 제출은 버튼(`/complete`)뿐 | 평소대로 |
| **`true`** (`LIFE_01_SCHEDULE`·`LIFE_04_SCHEDULE_EDIT`) | 진입 화면에서 **마이크 열림. 예/아니오만 받는다** | `message`가 **반드시 예/아니오 질문으로 끝난다** (서버 템플릿이 붙인다) |

`voice_confirm` action이 열려 있는 동안 온 발화는 `is_answer_to_question`으로만 해석한다 —
`true`면 서버가 그 자리에서 complete하고(앱이 `/complete`를 부르지 않는다) `context`에서
`action_progress_id`가 빠진다. `false`면 `abandoned`. `null`이면 고정 문구
"화면에서 고치시거나, 맞으면 '응'이라고 말씀해 주세요"와 함께 같은 action을 다시 보낸다.

### 1-4. action 카탈로그 — 게이트 6 + 업무 단계 17

`ACTION_MASTER` 시드와 1:1이다. 세부(필드 스키마·난이도·`feasible`)는
`docs/02-glossary-and-ids.md` 2절.

| `action_id` | family | 필수 fields | `failure_mode` | `voice_confirm` |
|---|---|---|---|---|
| `FIN_01_INQUIRY_ACCOUNT` | TASK_STEP | (없음) `ref?` | `envelope` | false |
| `FIN_02_INQUIRY_CARD` | TASK_STEP | (없음) `ref?` | `envelope` | false |
| `FIN_03_INQUIRY_INSURANCE` | TASK_STEP | (없음) | `envelope` | false |
| `FIN_04_TRANSFER` | TASK_STEP | `recipient` `amount` | `envelope` | false |
| `FIN_05_BILLPAY` | TASK_STEP | `payee` `amount` | `envelope` | false |
| `FIN_06_AUTOPAY` | TASK_STEP | `payee` `amount` `cycle` | `envelope` | false |
| `FIN_07_REISSUE_APPLY` | TASK_STEP | (없음) | `envelope` | false |
| `FIN_07_REISSUE_PICKUP` | TASK_STEP | (없음) — `feasible='N'`, **와이어에 안 나감** | — | false |
| `FIN_08_CONSULT_PRODUCT` | TASK_STEP | `topic?` `preferred_at?` — `feasible='N'` | — | false |
| `FIN_09_CONSULT_LOAN` | TASK_STEP | 위와 같음 — `feasible='N'` | — | false |
| `FIN_10_CONSULT_GENERAL` | TASK_STEP | 위와 같음 — `feasible='N'` | — | false |
| `FIN_11_FAVORITE` | TASK_STEP | `alias` `account_number` | `envelope` | false |
| `FIN_12_MAIN_ACCOUNT` | TASK_STEP | `account` | `envelope` | false |
| `FIN_13_CANCEL_RESERVATION` | TASK_STEP | `reservation` | `envelope` | false |
| `FIN_14_GUIDE` | TASK_STEP | `topic?` | `envelope` | false |
| `LIFE_01_SCHEDULE` | TASK_STEP | `title` `date` (`time?` `place?`) | `envelope` | **true** |
| `LIFE_04_SCHEDULE_EDIT` | TASK_STEP | `schedule` | `envelope` | **true** |
| `SELF_AUTH` | GATE | `method` `secret` | **`sync_4xx`** | false |
| `PHONE_VERIFY` | GATE | `phone_number` `otp_code` | **`sync_4xx`** | false |
| `PLACE_SEARCH` | GATE | `selected_org_id`(choice) | `envelope` | false |
| `CERT_AUTH` | GATE | 해커톤: `PHONE_VERIFY`로 대체 | — | false |
| `VIDEO_CALL` / `E_SIGNATURE` | GATE | 미구현 — 신호 자체가 발생하지 않는다 | — | false |

★ **필수 필드가 0개인 action은 진입 화면 없이 곧바로 게이트/실행으로 간다.**
★ **`feasible='N'`인 action은 클라이언트에 내려보내지 않는다** — 서버가 예약 초안 생성
(`FR-C-VISIT-02`)으로 넘어가고 앱은 `next{kind:"state", id:"VISIT_REQUIRED"}`를 받는다.
★ **`INFO_INPUT`·`ADDRESS`는 action이 아니다.** 필드 타입(`text` 등 / `place`)이고,
난이도 가중치는 1-2절 표에 있다.

---

## 2. `kind: "state"` — 업무 진행 상태

업무 단계와 무관하거나, 단계 진행의 결과로 발생하는 상태 변화다.

| `id` | 발생 조건 | 앱이 여는 화면 (참고 — 계약이 아니다) |
|---|---|---|
| `INQUIRY_COMPLETED` | 조회형 업무 완료 | `S-INQUIRY-RESULT` |
| `REAUTH_REQUIRED` | 민감정보 게이트 5분 초과 | `S-SENSITIVE-REAUTH` |
| `CHANNEL_SWITCH_SUGGESTED` | CHN-02 점수 임계값 미만 | `S-CHANNEL-SWITCH-SUGGEST` |
| `VISIT_REQUIRED` | 대면 단계 도달 (`feasible='N'`) | `S-VISIT-PACKAGE` |
| `RESERVATION_DRAFT_READY` | 예약 초안 준비 완료 | `S-RESERVATION-DETAIL` |

### 2-1. `INQUIRY_COMPLETED`

```jsonc
{
  "kind": "state", "id": "INQUIRY_COMPLETED",
  "data": {
    "inquiry_type": "account",           // "account" | "card" | "insurance"
    "summary": "국민은행 통장 잔액이에요",
    "items": [
      { "title": "국민은행 1234",
        "display": [ { "label": "잔액", "value": "320,000원" } ],
        "sub_items": [
          { "display": [
              { "label": "9월 3일 · 연금",    "value": "+ 850,000원" },
              { "label": "9월 1일 · 전기요금", "value": "- 42,300원" } ] }
        ] }
    ],
    "empty_action": null
  }
}
```

**결과가 비어 있을 때**:
```jsonc
"items": [],
"empty_action": { "message": "아직 연결된 계좌가 없네요.",
                  "action": "LINK_ACCOUNT", "label": "계좌 연결하기" }
```

★ **`action`은 의미 코드다** — 화면 ID가 아니다. `options[].id`(`go_offline`)·
`actions[].id`(`confirm`)와 같은 성격이다. **막다른 화면을 만들지 않는다**는 원칙에 따라
빈 결과에도 반드시 다음 행동이 붙는다.

### 2-2. `REAUTH_REQUIRED`

```jsonc
{
  "kind": "state", "id": "REAUTH_REQUIRED",
  "data": { "methods": ["BIOMETRIC", "PIN"], "resume_hint": "잔액 확인" }
}
```

**대화 경로에서는 조회를 실행하지 않고 이 신호를 먼저 내려보낸다.** 인증 성공
(`POST /auth/step-up`) 후 클라이언트가 **원래 발화를 재전송하지 않아도** 되도록, 서버가
진행중 업무를 들고 있다가 이어서 처리한다.

> 리소스 경로(직접 `GET /accounts`)에서는 신호가 아니라 `401 REAUTH_REQUIRED`가 온다.
> **같은 조건이라 같은 이름을 쓴다.** 두 경로의 처리 방식만 다르다 —
> 대화 경로는 재전송 없음, 리소스 경로는 원 요청 재시도.

### 2-3. `CHANNEL_SWITCH_SUGGESTED` ⚠️ 문구가 가장 조심스럽다

```jsonc
{
  "kind": "state", "id": "CHANNEL_SWITCH_SUGGESTED",
  "data": {
    "task_summary": "딸에게 5만원 보내기",
    "options": [
      { "id": "go_offline", "label": "지점에서 도움받기" },
      { "id": "continue",   "label": "계속 해보기" }
    ]
  }
}
```

- ★ **전환 사유를 담는 필드가 없다. 의도적이다.** 점수·가중치·"어려워하시는 것 같아"류는
  **어떤 필드에도 담기지 않는다.**
- 선택 결과는 **`POST /conversations/messages`로** 보낸다 — 버튼 탭과 음성 응답이 같은
  처리를 타야 한다.
- `continue`를 고르면 **같은 업무 인스턴스 안에서는 다시 제안하지 않는다.**

### 2-4. `VISIT_REQUIRED`

```jsonc
{
  "kind": "state", "id": "VISIT_REQUIRED",
  "data": {
    "completed": { "label": "신청 완료", "receipt_number": "2026-0913",
                   "description": "통장 재발급 신청은 다 끝났어요" },
    "remaining": { "label": "남은 일", "description": "통장 실물만 받으러 한 번 다녀오시면 돼요" },
    "preparation": ["신분증"],
    "expected_duration_display": "10분",
    "draft_ready": true
  }
}
```

최대 선처리 원칙을 구현하므로 **끝난 것 → 남은 것 → 준비물** 순서가 데이터에도 반영된다.
`draft_ready: false`면 초안 생성 실패(거주지 미등록·전 지점 만석) — 지점을 직접 고르는
경로만 연다.

### 2-5. `RESERVATION_DRAFT_READY`

`GET /reservations/draft` 응답과 **같은 draft 스키마**를 쓴다.

```jsonc
{
  "kind": "state", "id": "RESERVATION_DRAFT_READY",
  "data": {
    "draft": { /* docs/04-endpoints.md 6-1의 draft 객체 그대로 (receipt_number 포함) */ },
    "display": [
      { "label": "어디서",      "value": "○○지점 (걸어서 10분)" },
      { "label": "언제",        "value": "9월 15일 (화) 오후 3시 30분" },
      { "label": "준비물",      "value": "신분증" },
      { "label": "걸리는 시간", "value": "10분" }
    ],
    "reason_display": "화요일 병원 가시는 길에 있어서요",
    "time_estimated_notice": "병원이 몇 시인지는 몰라서 좀 늦게 잡아뒀어요. 시간 바꾸셔도 돼요.",
    "actions": [
      { "id": "confirm",     "label": "이대로 예약 신청" },
      { "id": "change_org",  "label": "다른 지점으로" },
      { "id": "change_slot", "label": "다른 시간으로" }
    ]
  }
}
```

- `reason_display`는 `draft.source == "visit03_optimized"`일 때만. **최적화 제안이 없으면
  이유를 억지로 만들지 않는다.**
- `time_estimated_notice`는 `draft.time_estimated == true`일 때만. **추정치임을 숨기지 않는다.**
- `change_org`/`change_slot`은 **클라이언트 내부 이동**. **`confirm`만 서버 왕복.**

---

## 3. `next: null`인 경우

업무가 끝났거나 잡담이면 `next`가 없다. 클라이언트는 현재 화면을 유지하거나 홈으로 돌아간다
— **어느 쪽인지는 클라이언트가 정한다.**

★ **마이크는 항상 다시 연다.** 화면 전환 규칙과 무관하게, `next: null`은 "이번 턴이 끝났다"는
뜻이지 "대화가 끝났다"는 뜻이 아니다. 홈으로 복귀하더라도 듣기 상태로 진입한다 —
"말하기" 버튼은 **끊긴 것을 되살리는 용도**이지 매 턴 누르는 것이 아니다.

> 서버가 "홈으로 가라"를 지시하지 않는 이유: 사용자가 조회 결과를 보는 중에 다음 발화를
> 하는 경우가 흔해서, 화면을 강제로 접으면 대화가 끊긴다.

---

## 4. 대화 응답이 담지 **않는** 것

**클라이언트 내부 이동은 `next`의 대상이 아니다.**

| 전환 | 계기 |
|---|---|
| 예약 상세 → 지점 선택 / 시각 선택 | "다른 지점으로" · "다른 시간으로" 버튼 |
| 설정·목록류 화면 전체 | 대화 맥락이 없는 리소스 화면 |
| `401 REAUTH_REQUIRED` → 재인증 | dio 인터셉터 (리소스 경로) |
| FCM 알림 탭 → 딥링크 | go_router |

**서버가 지시하는 전환만** 대화 응답에 실린다.
