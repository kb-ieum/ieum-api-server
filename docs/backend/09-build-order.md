# BE 09. 구현 순서 · 통합 지점 · 완료 기준


## 1. Day 0 (셋이 함께, 반나절)

**이 반나절이 남은 기간의 병렬성을 결정한다. 건너뛰면 매일 충돌한다.**

- [ ] ⚠️ **Spring AI ↔ Boot 4 호환 확인** — 최우선. 안 맞으면 Boot 3.x로 내리거나
      `RestClient` 직접 호출로 전환 (`backend/01-architecture.md` 1-1절)
- [ ] **`contract` 확정·동결** (`backend/02-contract.md`)
- [ ] DB 스키마 초안 + **Flyway 대역 분배** (A: `V1xx` / B: `V2xx` / C: `V3xx`)
- [ ] **목데이터·시드 형태 합의** — C가 만드는 계좌·거래를 A는 문구 생성에, B는 일정 자동
      감지에 쓴다. 나중에 바꾸면 셋 다 영향받는다
- [ ] `common/` 소유자 지정 (한 명)
- [ ] `application-{lane}.yml` 분리
- [ ] 빈 프로젝트에 **패키지 골격만** 만들고 커밋 → 이후 각자 자기 패키지만 건드림

---

## 2. 병렬 구간 (대기 없음)

★ **남의 포트는 자기 테스트용 스텁으로 대체한다 — 상대 완성을 기다리지 않는다.**

### 레인 A — 대화·인지
```
1. 대화 API 골격 (POST 접수 → request_id, GET 폴링)  ← 목 응답으로 먼저
2. 인메모리 세션 저장소 + TTL 30분
   ★ ACTION_MASTER 시드 먼저 — LLM 카탈로그가 여기서 생성된다 (04-conversation-pipeline 3-2절)
3. CONVERSATION_SESSION / CONVERSATION_MESSAGE
4. LLM 파싱 (스키마 강제 확인 ★) → 프롬프트 조립
5. STT 후처리 (용어사전 30~50개 + 숫자/날짜 정규화)
6. 업무 큐 판단 로직 + ActionHandler 디스패치 (Map<ActionId, ActionHandler> 하나)
7. 응답 문구 템플릿 + empathy_line 조립
8. Typecast TTS + /media/tts 서빙
```

### 레인 B — 판정·방문·일정
```
1. 마스터 시드 3종 (TASK_TYPE / TASK_STEP / ACTION_MASTER)
2. CHN-01 순수 룰 + 단위 테스트          ← 외부 의존 없어 제일 먼저 끝난다
3. CHN-02 점수 + ★페르소나 검산 테스트
4. TaskProgressPort 구현 (CHN-03)
5. 지점·슬롯 마스터 + 슬롯 생성 배치
6. VISIT-02 초안 → VISIT-03 최적화 → VISIT-04 확정
7. LIFE 일정 CRUD + 자동 감지
8. FCM 알림 스케줄러
```

### 레인 C — 인증·금융
```
1. Security 설정 + JWT 필터 + 에러 형식 통일
2. SMS/OTP + ticket → 가입·로그인·토큰 갱신
3. credential (PIN 해시 / Android Keystore 생체 서명 검증)
4. 민감정보 게이트 (AuthGatePort)
5. 계좌 연동 2단계 동의 + 조회 API 5종
6. TransferPort + MockTransferAdapter (★실패 주입 포함)
7. 송금 검증 5단계 → 멱등성 → unknown 처리
8. 즐겨찾기·대표계좌·자동이체
```

---

## 3. 통합 지점 — **두 개만 둔다**

해커톤에서 통합은 비용이 크다. **FIN-04가 돌면 Type A/B가 전부 같은 경로를 타고,
FIN-07이 돌면 나머지 구조가 전부 검증된다.**

### 통합 ① — "말 한마디 → 대화 응답 한 번 왕복" (FIN-04 송금)

```
A: POST /conversations/messages → LLM 파싱 → ActionHandler 디스패치
   + POST /actions/{id}/complete · PATCH /actions/{id}/fields · GET /actions/{id}
C: FIN-04 핸들러 → 검증 5단계 → SELF_AUTH 신호
   POST /actions/{id}/complete (SELF_AUTH) → PIN 검증 → 송금 실행
   ※ 그 전에 FIN_04_TRANSFER action의 fields가 다 차야 한다 (PATCH → complete)
B: TaskProgressPort로 단계 완료 처리
A: TurnResumePort → 대화 응답 → 폴링 → TTS
```

**완료 기준**:
- [ ] "딸한테 5만원 보내줘" 한 번에 `S-EXEC-CONFIRM`까지 도달
- [ ] PIN 검증 실패가 **동기 401**로, 성공이 **202 + 폴링**으로 갈라지는지
- [ ] 잔액 부족이 **HTTP 에러가 아니라 대화 응답**으로 오는지
- [ ] `TRANSACTION.idempotency_key` 중복 시도가 막히는지
- [ ] `TASK_INSTANCE`가 `completed`가 되는지

### 통합 ② — FIN-07 통장 재발급(완전대면 1단계) + 예약

**예약 생애주기(초안 → 최적화 → 확정)가 드러나는 시나리오.** 2026-09-08 팀 결정으로
원격 신청 단계를 없애 완전대면 1단계가 됐다 — 다단계 전환·최대 선처리는 더 이상 이
시나리오로 시연되지 않는다 (`kb-algorithm-study/ieum-spec#2`, `backend/10-channel-visit-rules.md` 1-5·1-7절).

```
A: "통장을 잃어버려서" → FIN-07 파싱 → "재발급 도와드릴까요?" 확인
B: CHN-01 → 완전대면(1-5절 예외, FIN_08~10과 동일) → VISIT-02 초안 자동 생성 → VISIT-03 최적화
A: RESERVATION_DRAFT_READY 안내 (지점·시간 제시)
B: GET /reservations/draft → POST /reservations → 슬롯 −1 + 단계 completed
```

★ 진입 action(`FIN_07_REISSUE_APPLY`)의 실제 구현은
`finance.reissue.ReissueActionHandler`(이슈 #102) — 필드·게이트 없이 디스패치되는 즉시
`HomeLocationPort`로 집 좌표를 읽고 `ReservationDraftPort.createFromHome`으로 초안을
자동 생성해 `RESERVATION_DRAFT_READY`를 돌려준다. 단계 완료는 위 표대로 예약 확정
시점(`ReservationService.confirm`)에만 일어난다.

**완료 기준**:
- [ ] "재발급 도와드릴까요?" 확인 없이 곧바로 예약이 잡히지 않는지
- [ ] `FIN_07_REISSUE_APPLY`가 `feasible='N'`이라 클라이언트에 내려가지 않는지
- [ ] 병원 일정이 있을 때 초안이 **B지점으로 갱신**되고 `optimization_reason`이 채워지는지
- [ ] 병원 일정에 시각이 없어 `time_estimated: true`가 오는지
- [ ] **`POST /reservations`에서만** 슬롯이 차감되는지 (그 전엔 안 줄어드는지)
- [ ] 단계가 예약 확정 시 `completed`가 되는지
- [ ] 취소 시 슬롯이 복원되는지

### action 모델 검증

- [ ] `Map<ActionId, ActionHandler>` **하나로** 디스패치하는지 (task/gate 분기가 없는지)
- [ ] `ACTION_MASTER.field_schema[].persist=false`인 필드(PIN·OTP)가 **`field_values`에 저장되지 않는지**
- [ ] `failure_mode`대로 응답하는지 — `SELF_AUTH` 실패는 **동기 401**, 잔액 부족은 **대화 응답**
- [ ] 인스턴스 생성 시 `ACTION_PROGRESS.field_values`에 **전 필드 골격**이 만들어지는지 (빈 건 null)
- [ ] LLM 카탈로그가 **`ACTION_MASTER`에서 생성**되는지 (프롬프트에 손으로 적지 않았는지)
- [ ] 카탈로그에 `[FIN]`/`[LIFE]` 도메인 태그가 붙는지
- [ ] **상태로 카탈로그를 필터링하지 않는지** (캐시 무효화 + 대화 갈래 소실)
- [ ] `action_progress_id` → `TASK_STEP_PROGRESS.progress_id` 매핑으로 **멱등성이 유지되는지**
- [ ] 게이트가 없는 업무(`FIN_11/12/13`, `LIFE_01/04`)도 **`complete`에서 확인을 거치는지**

---

## 4. 데모 시나리오별 완료 기준 (최종 점검)

| # | 시나리오 | 확인 |
|---|---|---|
| 1 | 말벗 일정 등록 | 공감 한마디가 **업무 문장 앞에** 붙는지 / `LIFE_01_SCHEDULE` action의 `complete` **전에는 저장하지 않는지** / 장소·좌표가 저장되는지 / ★ **CHN 점수를 계산하지 않는지**(domain=LIFE — 10-channel-visit-rules 1-0절) |
| 2 | 음성 조회 | 5분 초과 시 `next{kind:"state", id:"REAUTH_REQUIRED"}` **선제 신호**가 오는지 / `INQUIRY_COMPLETED`의 `display` 순서 |
| 3 | 음성 송금 (페르소나 A) | 통합 ①과 동일 |
| **3-B** | **대면 전환 (페르소나 B)** | 재시도 1 + 혼란 1에서 **47점**으로 떨어지는지 (61 − 6 − 8) / `CHANNEL_SWITCH_SUGGESTED`에 **사유 필드가 없는지** / "계속 해보기" 후 **재제안하지 않는지** |
| 4 | 대면 판정 + 최대 선처리 | 통합 ②의 앞부분 |
| 5 | 방문 최적화 + 확정 | 통합 ②의 뒷부분 |

---

## 5. 구현 순서 권장 (레인 내부)

**공통 원칙: 데모 시나리오 순서를 따른다.**
시나리오 3(송금)이 돌면 Type A/B가 전부 같은 경로를 타므로 **가장 먼저 끝내야 할 것은
송금이다.**

```
우선순위 1 — 시나리오 3이 도는 데 필요한 것
  A: 대화 API + LLM 파싱 + 문구 조립
  B: CHN-01/02/03 + 마스터 시드
  C: 인증 + 계좌 조회 + 송금

우선순위 2 — 시나리오 4·5가 도는 데 필요한 것
  B: VISIT-02/03/04 + 지점·슬롯
  A: S-VISIT-PACKAGE 문구

우선순위 3 — 시나리오 1·2
  B: LIFE 일정 + 자동 감지
  C: 카드·보험 조회

우선순위 4 — 나머지
  즐겨찾기 관리 화면, 자동이체 해지, FCM 알림, 예약 목록
```

---

## 6. ⚠️ 이것만은 하지 마라

| 하지 말 것 | 왜 |
|---|---|
| 컨트롤러를 최상위 `controller/`에 모으기 | 세 명의 공용 충돌 지점이 된다 |
| 다른 모듈 서비스를 직접 주입 | R1 위반 — 가장 흔한 사고 |
| 다른 모듈 엔티티를 `@ManyToOne`으로 | R4 위반 |
| `contract`를 혼자 고치고 push | 나머지 둘의 빌드가 깨진다 |
| 목 어댑터를 **성공 경로만** 구현 | 데모 중 예외가 났을 때 대응 방법을 아무도 모른다 |
| 수치를 코드에 상수로 흩뿌리기 | 리허설에서 못 고친다 |
| PIN 실패 카운트를 세기 | **시연 도중 잠기면 데모가 중단된다** |
| 시드에 절대 날짜 박기 | 데모 당일에 과거가 된다 |
| 성공 후에 `TRANSACTION` insert | "결과를 모르는" 상태를 기록할 곳이 없어진다 |
| 예약 초안을 `RESERVATION` 테이블에 | 슬롯 카운터 의미가 흐려지고 정리 배치가 필요해진다 |
| LLM을 채널 판정에 쓰기 | 같은 입력에 같은 결과가 나와야 한다 |
| LLM 호출을 턴당 2회 이상으로 | 지연·비용이 호출 수만큼 는다. ★ 금지는 아니다 — 정확도 이득이 크면 쪼개도 된다 |
