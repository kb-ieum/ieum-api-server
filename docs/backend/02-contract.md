# BE 02. `contract` 모듈 — Day 0에 동결하는 공유 계약


## 0. 이 모듈의 규칙

`contract`만은 **공유 자산**이라 나중에 고치면 세 명이 동시에 깨진다.

> **개발 첫날 30~60분을 들여 셋이 같이 정하고, 그 뒤에는 바꾸지 않는다.**
> 변경이 필요하면 **세 명이 같이 있는 자리에서만.** 혼자 바꾸고 push하면 나머지 둘의 빌드가 깨진다.

**`contract`에는 로직이 없다.** 인터페이스 · record · enum만 들어간다.
어떤 모듈에도 의존하지 않는다.

### ⚠️ 아래 시그니처는 **제안**이다
`docs/`가 동결 **대상 목록**과 각 항목의 근거 문서까지 정해뒀지만, 정확한 시그니처는
"Day 0에 셋이 함께 확정"으로 남겨져 있다. 아래는 그 근거 문서들로부터 유도한 초안이므로,
**Day 0에 셋이 읽고 합의한 뒤 동결한다.** 필드 이름은 API 계약(`shared/03`, `shared/04`)과
1:1로 맞춰뒀으니 바꾸려면 그쪽도 같이 봐야 한다.

---

## 1. 동결 대상 목록

| 항목 | 근거 문서 |
|---|---|
| `Envelope` / `NextDirective` / `DisplayItem` | `ieum-spec/shared/03-api-contract.md` 4절 |
| `ActionHandler` / `ActionOutcome` | `docs/backend/01-architecture.md` 3절 |
| `TaskProgressPort` / `TurnResumePort` | `docs/backend/01-architecture.md` 5-1절 |
| `ErrorCode` enum | `ieum-spec/shared/03-api-contract.md` 6-3절 |
| `Money` / `ActionId` / `StateId` / `ActionProgressId` | `ieum-spec/shared/03-api-contract.md` 1·7절 |

---

## 2. `contract/envelope/` — 대화 응답

```java
package com.kbieum.backend.contract.envelope;

/** 대화 응답. ieum-spec/shared/03-api-contract.md 4절과 1:1. */
public record Envelope(
        String message,             // 항상 non-null. 빈 문자열 금지
        String audioUrl,            // nullable — TTS 실패 시 null
        NextDirective next,         // nullable — 더 진행할 것 없으면 null
        TurnContext context         // nullable — 업무 진행 중일 때만
) {
    public static Envelope of(String message) { return new Envelope(message, null, null, null); }
}

public record NextDirective(
        Kind kind,                  // ACTION | STATE
        String id,                  // ActionId / StateId 의 value()
        Map<String, Object> data    // ieum-spec/shared/05-next-data-schemas.md
) {
    public enum Kind { ACTION, STATE }   // JSON은 소문자 "action"/"state"

    public static NextDirective ofAction(ActionId id, Map<String,Object> data) { ... }
    public static NextDirective ofState(StateId id, Map<String,Object> data) { ... }
}

/** ACTION_MASTER.action_id. 업무 단계와 게이트가 같은 네임스페이스를 쓴다. */
public record ActionId(String value) { }

/** 필드 하나. next{kind:"action"}의 data.fields 원소 — 순서가 계약이다. */
public record FieldView(
        String key,                 // ★ 영문. ieum-spec/shared/06-actions-and-fields.md 2-1절 카탈로그
        String label,               // 한국어. 서버가 내려준다
        String type,                // money | ref | account_no | text | date | time
                                    // | datetime | enum | place | choice | secret
        Object value,               // 원값. null이면 미충족. ★ secret은 항상 null
        String display,             // 서버가 포맷한 문자열. null 가능
        List<String> options,       // enum/choice일 때만
        boolean required,
        String filledVia            // voice | touch | text | null
) { }

/** 표시값. ★ 객체가 아니라 리스트로 담는다 — 순서가 계약이다. */
public record DisplayItem(String label, String value) { }

public record TurnContext(
        ActionProgressId actionProgressId   // ★ 유일한 진행 식별자. 되돌려줄 값
) { }
// 서버가 이것을 TASK_STEP_PROGRESS.progress_id로 매핑해 TRANSACTION.idempotency_key에 쓴다.
// 클라이언트는 단계 구조를 몰라도 된다.
```

**⚠️ `data`를 `Map<String,Object>`로 둔 이유**: `next.data`의 스키마가 `id`마다 다른
판별합집합이라 타입 하나로 못 묶는다. 각 모듈이 자기 스키마의 빌더를 갖고 `Map`으로 내보낸다.
타입 안전을 원하면 `sealed interface NextData` + 구현체들로 갈 수 있다.
★ **`contract`는 FE 화면을 알지 않는다** — 화면 ID가 계약에서 사라졌기 때문이다.
`FieldView`처럼 **도메인 데이터**를 담는 record는 R2 위반이 아니다.

---

## 3. `contract/action/` — action 핸들러 레지스트리 ★ 하나뿐이다

```java
package com.kbieum.backend.contract.action;

/**
 * action 하나를 처리하는 핸들러. 각 도메인 모듈이 구현하고 @Component로 등록한다.
 * 허브(conversation/turn)는 Map<ActionId, ActionHandler> 하나로 디스패치만 한다.
 *
 * ★ 게이트(SELF_AUTH)와 업무 단계(FIN_04_TRANSFER)가 같은 인터페이스를 구현한다.
 *   허브는 둘을 구분하지 않는다 — ACTION_MASTER.family는 서버 내부 분류일 뿐이다.
 * ★ action을 추가할 때 허브를 수정하지 않는다 — 자기 패키지에 구현체 1개를 추가한다.
 */
public interface ActionHandler {

    /** 이 핸들러가 담당하는 action. 예: "FIN_04_TRANSFER" / "SELF_AUTH" */
    ActionId supports();

    /**
     * action 완료 처리. 필드가 덜 찼으면 되묻고, 게이트가 필요하면 신호를 담아 돌려준다.
     * 게이트 결과로 재개하는 경우도 이 메서드로 들어온다.
     *
     * 실패 시: ACTION_MASTER.failure_mode가 'sync_4xx'면 예외를 던져 동기 4xx로 즉답하고,
     *         'envelope'면 ActionOutcome에 담아 대화 응답으로 만든다.
     */
    ActionOutcome complete(ActionRequest request);
}

public record ActionId(String value) {
    public static final ActionId FIN_04 = new ActionId("FIN_04_TRANSFER");
    public static final ActionId SELF_AUTH = new ActionId("SELF_AUTH");
    // ... ieum-spec/shared/05-next-data-schemas.md 1-4절 카탈로그와 1:1
}

public record ActionRequest(
        String userId,
        String sessionId,
        ActionProgressId actionProgressId,   // nullable — 첫 턴(생성 전)이면 null
        Map<String, Object> fields,          // 지금까지 채워진 필드. ★ 키는 영문
        Map<String, Object> transientFields  // persist:false 필드 (PIN·OTP). 저장하지 않는다
) { }

/** 핸들러가 돌려주는 것. 대화 응답 조립은 허브가 한다(문구 템플릿 + empathy_line). */
public record ActionOutcome(
        Status status,
        String message,                // 문장 (고정 템플릿, 값 치환 완료)
        NextDirective next,            // nullable
        List<String> missingFields     // 아직 못 채운 필드 키 (되물을 때)
) {
    public enum Status { AWAITING_INPUT, AWAITING_GATE, COMPLETED, FAILED }
}
```

### 3-1. ★ 왜 하나인가

데이터 모델이 `ACTION_MASTER` / `ACTION_PROGRESS` **한 벌**인데 핸들러가 업무용·게이트용
두 벌로 갈리면 **허브에 "이건 업무니까 A로, 이건 게이트니까 B로" 분기가 되살아난다.**
계약에서 없앤 구분이 백엔드 안쪽에서 부활하는 셈이다.

```java
// conversation/turn/ActionDispatcher.java — 이게 전부다
private final Map<ActionId, ActionHandler> handlers;   // List<ActionHandler> 주입 → supports()로 맵

ActionOutcome dispatch(ActionId id, ActionRequest req) {
    var h = handlers.get(id);
    if (h == null) throw new UnknownActionException(id);
    return h.complete(req);
}
```

| action | 구현 모듈 |
|---|---|
| `SELF_AUTH` · `PHONE_VERIFY` | `auth` (레인 C) |
| `PLACE_SEARCH` | `visit` (레인 B) |
| `FIN_04~06`, `FIN_11~13` | `finance` (레인 C) |
| `LIFE_01`, `LIFE_04` | `schedule` (레인 B) |

★ **LLM이 `action_id`를 고르면 그 문자열 하나로 도메인 모듈까지 도달한다.** 허브는 어떤
업무가 있는지도, 어느 모듈이 맡는지도 모른다.

---

## 4. `contract/port/` — 모듈 간 유일한 통로

```java
package com.kbieum.backend.contract.port;

/** channel 모듈이 구현. action 핸들러(finance/visit/schedule/auth)가 단계 완료를 알릴 때 쓴다. */
public interface TaskProgressPort {
    /** in_progress 전환 시 TASK_INSTANCE + 전 단계 TASK_STEP_PROGRESS(pending)를 만든다. */
    String createInstance(String userId, String sessionId, ActionId actionId);

    /** 현재 대기 단계 조회 */
    StepView currentStep(String taskInstanceId);

    void completeStep(ProgressId progressId);
    void failStep(ProgressId progressId);
    void abandonInstance(String taskInstanceId);

    /** action 진행 기록 (ACTION_PROGRESS) */
    void recordAction(ActionProgressId apId, ActionId id,
                          Map<String,Object> payload, boolean success);

    record StepView(String stepId, ProgressId progressId, int stepOrder,
                    ActionId stepActionId, List<ActionId> requiredGates,
                    boolean inPerson, int expectedDurationMin) { }
}

/**
 * conversation(레인 A)이 구현. 다른 레인이 소유한 엔드포인트(예: /actions/{id}/complete)가
 * 검증을 마친 뒤 "이제 대화 응답을 만들어 달라"고 넘기는 지점.
 * → 202 { request_id } 를 돌려줄 수 있도록 requestId를 반환한다.
 */
public interface TurnResumePort {
    String resume(String sessionId, ActionProgressId actionProgressId, ActionOutcome outcome);
}

// ★ InterfaceVerifier는 없어졌다 — ActionHandler로 흡수됐다 (3절).
//   게이트 검증도 "action을 완료한다"의 한 형태이므로 별도 인터페이스를 두지 않는다.
//   failure_mode='sync_4xx'인 action의 핸들러가 실패 시 AUTH_FAILED를 던져 동기 4xx로 즉답한다.

/** auth 모듈이 구현. 민감정보 게이트(5분) 확인. */
public interface AuthGatePort {
    boolean isFresh(String userId, String deviceId);   // 5분 이내면 true
    void touch(String userId, String deviceId);        // 인증 성공 시각 갱신
}

/** auth 모듈이 구현. finance의 계좌 API가 세션과 account_link SMS ticket을 검증할 때 쓴다. */
public interface AccountAccessAuthPort {
    String authenticate(String accessToken, String deviceId);
    void verifyAccountLinkTicket(String ticket, String authenticatedUserId);
}

/** auth 모듈이 구현. finance가 USER 엔티티를 직접 참조하지 않고 대표계좌를 연결한다. */
public interface RepresentativeAccountPort {
    void setRepresentativeAccount(String userId, String accountId);
}

/** schedule 모듈이 구현. VISIT-03이 같은 날 장소 있는 일정을 읽을 때. */
public interface SchedulePort {
    List<ScheduleView> findWithAddressOn(String userId, LocalDate date);
    record ScheduleView(String scheduleId, String title, LocalDate date,
                        LocalTime time,        // nullable — 시각 없을 수 있다
                        double lat, double lng) { }
}

/** visit 모듈이 구현. 세션 인메모리 초안에 대한 접근. */
public interface ReservationDraftPort {
    void create(String sessionId, String taskInstanceId, ProgressId stepProgressId);
    Optional<DraftView> get(String sessionId);
    void clear(String sessionId);
    /** 집 좌표 기준 가장 가까운 지점의 초안을 자동 생성한다(FIN-07 등 완전대면 진입 action용). */
    Optional<DraftView> createFromHome(String sessionId, String taskInstanceId,
            ProgressId stepProgressId, double homeLat, double homeLng);
    record DraftView(String orgId, String slotId, OffsetDateTime visitDatetime,
                     String source, String optimizationReason, boolean timeEstimated) { }
}

/** auth 모듈이 구현. 회원가입 때 등록한 사용자 집 좌표 조회. */
public interface HomeLocationPort {
    Optional<HomeLocation> findHome(String userId);
    record HomeLocation(double lat, double lng) { }
}

/** auth 모듈이 구현. schedule이 ADDRESS를 직접 조회하지 않고 일정 장소를 표시·검증할 때 쓴다. */
public interface AddressPort {
    Optional<AddressView> findById(String addressId);
    record AddressView(String addressId, String addressText, Double lat, Double lng) { }
}
```

---

## 5. `contract/value/` — 값 객체

```java
package com.kbieum.backend.contract.value;

/** 금액. ★ 항상 정수(원). 문자열·소수 금지. */
public record Money(long won) {
    public String display() { /* "50,000원" — ★ 표시 문자열은 서버가 만든다 */ }
}

/** TASK_STEP_PROGRESS.progress_id. ★ 그대로 멱등성 키로 쓰인다. */
public record ProgressId(String value) { }

/** action ID (닫힌 집합 23 = 게이트 6 + 업무 단계 17) */
public enum ActionId {
    // family='GATE' — 6개. INFO_INPUT / ADDRESS 는 action 이 아니라 필드 타입이다
    SELF_AUTH, PHONE_VERIFY, PLACE_SEARCH,
    CERT_AUTH, VIDEO_CALL, E_SIGNATURE,         // 뒤 3개는 해커톤 범위 밖
    // family='TASK_STEP' — 17개. 목록은 ieum-spec/shared/06-actions-and-fields.md 2절
    FIN_01_INQUIRY_ACCOUNT, /* ... */ LIFE_04_SCHEDULE_EDIT
}

/**
 * 업무 진행 상태 코드.
 * ★ 화면 ID를 계약에 두지 않는다 — contract가 FE 화면을 알면 R2가 깨진다.
 *   서버는 "무엇이 일어났는지"를 말하고, 어느 화면을 열지는 앱이 정한다.
 */
public enum StateId {
    INQUIRY_COMPLETED,          // 조회형 업무 완료
    REAUTH_REQUIRED,            // 민감정보 게이트 5분 초과 (에러코드와 같은 이름 — 같은 조건)
    CHANNEL_SWITCH_SUGGESTED,   // CHN-02 점수 임계값 미만
    VISIT_REQUIRED,             // 대면 단계 도달
    RESERVATION_DRAFT_READY;    // 예약 초안 준비 완료

    public String value() { return name(); }
}


```

---

## 6. `contract/error/` — 에러 코드

```java
package com.kbieum.backend.contract.error;

/** ★ ieum-spec/shared/03-api-contract.md 6-3절 표와 1:1. 임의로 추가하지 않는다. */
public enum ErrorCode {
    VALIDATION_ERROR(400),
    TOKEN_EXPIRED(401),
    SESSION_EXPIRED(401),
    REAUTH_REQUIRED(401),
    DEVICE_NOT_REGISTERED(401),
    AUTH_FAILED(401),          // ★ 재시도 무제한 — 계정을 잠그지 않는다
    CONSENT_REQUIRED(403),     // ★ 계좌 등록 자체가 없을 때만. 출금동의 없음은 대화 응답
    NOT_FOUND(404),
    FIELDS_INCOMPLETE(400),    // ★ POST /actions/{id}/complete 에 필수 필드가 덜 찼을 때
    SLOT_UNAVAILABLE(409),
    ACTION_ALREADY_COMPLETED(409),
    RESERVATION_ALREADY_CANCELLED(409),
    FAVORITE_ALIAS_DUPLICATE(409),
    UPSTREAM_ERROR(502),
    UPSTREAM_TIMEOUT(504),
    INTERNAL_ERROR(500);
    // ...
}

public class ApiException extends RuntimeException {
    private final ErrorCode code;
    private final Object detail;   // nullable
}
```

`common/`의 `@RestControllerAdvice`가 `ApiException`을 잡아
`{ "error": { "code", "message", "detail" } }` 형태로 변환한다.
**Spring Security의 기본 401도 같은 형태로 맞춰야 한다** (`AuthenticationEntryPoint` 등록,
`05-auth.md` 참고).

---

## 7. ⚠️ 자주 하는 실수

| 실수 | 왜 안 되나 |
|---|---|
| `contract`에 엔티티를 넣는다 | R2 위반. `contract`는 로직도 영속도 갖지 않는다 |
| 포트를 안 만들고 다른 모듈 서비스를 직접 주입 | R1 위반. **가장 흔한 사고** |
| `Envelope.message`를 빈 문자열로 둠 | 음성이 기본인 서비스에서 침묵은 고장으로 읽힌다 |
| 클라이언트가 `progress_id`를 만들게 함 | **서버가 준 것을 되돌려받는다**. 그래야 앱 재시작을 견딘다 |
| `display`를 `Map`으로 내보냄 | **순서가 계약이다.** 반드시 `List<DisplayItem>` |
| 금액을 문자열/소수로 | 항상 `long` 원 단위 + 별도 `*_display` |
| 상태값을 한글로 | 코드·DB·API 전부 영문 스네이크 |
