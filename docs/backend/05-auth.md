# BE 05. 인증 (레인 C)


## 1. ★ 인증이 세 계층이다 — 서로를 대체하지 않는다

| 계층 | FR | 트리거 | 검증 위치 |
|---|---|---|---|
| **로그인 세션** | `FR-C-AUTH-05` | 모든 인증 필요 API | **Spring Security JWT 필터** |
| **민감정보 게이트** (5분) | `FR-C-AUTH-06` | 조회형(Type A) 업무 진입 | **각 핸들러가 직접** (`AuthGatePort`) |
| **업무 단계 인증** (`SELF_AUTH`) | `FR-C-CHN-03` | 실행형 업무 **매 건** | **auth 모듈의 `ActionHandler` 구현체** |

⚠️ **게이트를 막 통과했어도 송금은 `SELF_AUTH`를 다시 요구한다.**
금전 이동이라는 리스크 특성상 게이트를 재사용하지 않는다.

### 1-1. 왜 뒤의 둘을 Security 필터로 올리지 않는가
필터로 끌어올리려면 **"어느 API가 민감정보인가"를 필터가 알아야 해서** 오히려 복잡해진다.
필터가 보는 것은 **로그인 세션 하나**다.

---

## 2. Spring Security — JWT 필터 하나만

> #46 구현 상태: 아래 설정은 최종 통합 목표다. 인증 기능 구현 기간에는
> `anyRequest().permitAll()`을 사용하고 JWT 필터의 빈 등록과 Security 체인 등록을
> 유예한다. JWT 발급·검증 및 공통 401 응답 구현은 유지한다.
> PIN·생체·갱신/로그아웃·재인증 게이트·업무 인증 핸들러 구현 후 필터를 적용한다.

```
· 세션 STATELESS, CSRF 비활성 (순수 REST + 토큰)
· permitAll : /auth/sms/**, /auth/signup, /auth/login/**, /auth/token/refresh,
              /actuator/health
· 나머지 전부 authenticated
· JwtAuthenticationFilter
    Authorization 파싱 → JJWT 검증 → SecurityContext에 사용자 주입
    + X-Device-Id 검증 (없거나 불일치면 401 DEVICE_NOT_REGISTERED)
```

★ **인가 규칙은 만들지 않는다** — 이 앱에는 역할이 하나뿐이라(시니어 단일 액터) 권한 분기가
존재하지 않는다. `@PreAuthorize`도 쓸 일이 없다.

⚠️ **에러 응답 형식을 맞출 것**: `AuthenticationEntryPoint`를 등록해 Security 기본 401을
`{ "error": { "code", "message", "detail" } }` 형식으로 바꾼다. 안 하면 **인증 실패만 응답
모양이 달라져** 클라이언트가 두 형식을 다뤄야 한다.

### 2-1. 해시
Security를 쓰므로 **`BCryptPasswordEncoder`를 그대로 빈으로 등록**해 쓴다.
직접 해시를 구현하지 않는다.

---

## 3. 인증 수단 4종 (`FR-C-AUTH-01~04`)

| ID | 수단 | 저장 | 해커톤 |
|---|---|---|---|
| `FR-C-AUTH-01` | **PIN 4자리** | BCrypt 해시 → `AUTH_CREDENTIAL.credential_key` | **그대로 구현** |
| `FR-C-AUTH-02` | 생체인증 | 개인키는 Android Keystore, **공개키만 서버** | P-256 challenge 서명 검증 |
| `FR-C-AUTH-03` | SMS 인증 | OTP를 서버가 생성·보관(3분)·검증 | **그대로 구현** |
| `FR-C-AUTH-04` | 출금동의 인증 (ARS/전자서명) | — | **N → `FR-C-AUTH-03`(SMS)로 대체** |

**공통 원칙**: 각 인증 수단(및 기기)마다 별도 credential을 DB에 저장하고, 서버는 클라이언트가
보낸 값을 그 credential로 **검증만** 수행한다. **생체정보 자체나 원시 매칭 결과는 서버로
전송되지 않는다.**

### 3-1. Android Keystore 기반 생체인증
```
1. 기기에서 P-256 키페어 생성 → 개인키는 Android Keystore, 공개키는 서버 등록
2. 인증 시 서버가 challenge 발급 (60초)
3. OS 생체인증 통과 시에만 그 개인키 사용 허가
4. challenge에 전자서명
5. 서버가 등록된 공개키로 SHA256withECDSA 서명 검증
6. 제출 성공·실패와 관계없이 challenge를 소비해 재사용 차단
```

공개키는 X.509 DER를 padding 없는 Base64URL로 인코딩해
`AUTH_CREDENTIAL.credential_key`에 저장한다. challenge는 32바이트 난수이며
`LOGIN`·`STEP_UP`·`SELF_AUTH` 목적과 사용자·기기에 연결해 서버 메모리에 보관한다.
`SELF_AUTH`는 해당 업무 진행 건에도 연결한다. 개인키·challenge·signature·생체정보는
관계형 DB에 저장하지 않는다.

기기 재설치나 Android Keystore 키 무효화 시 기존 BIOMETRIC credential의 공개키를
새 공개키로 교체한다. 기기당 credential type별 한 행만 허용한다.

---

## 4. 로그인 세션 (`auth/session`)

| 토큰 | 수명 | 저장 |
|---|---|---|
| Access | **30분** | `AUTH_SESSION.access_token_hash` |
| Refresh | **14일** | `AUTH_SESSION.refresh_token_hash` |

토큰 원문은 저장하지 않고 SHA-256 해시만 저장한다. `expires_at`은 Refresh Token 만료 시각이며,
Access Token 만료 시각은 JWT의 만료 claim으로 검증한다.

★ **Refresh Token rotation**: 갱신 때마다 재발급하고 이전 것을 무효화
(`AUTH_SESSION.revoked_at`). 탈취 시 창을 줄이는 표준 처리.

**어떤 인증 수단으로 로그인했든 세션 발급 결과는 동일하다.**

로그아웃(`FR-C-AUTH-07`)은 `revoked_at` 기록.

---

## 5. 민감정보 접근 게이트 (`auth/gate`, `FR-C-AUTH-06`)

```
조회형(Type A) 업무 진입
  → DEVICE.last_sensitive_auth_at 확인
  → 5분 이내?  → 통과
  → 5분 초과?  → 리소스 경로: 401 REAUTH_REQUIRED
                 대화 경로:  next{kind:"state", id:"REAUTH_REQUIRED"} 선제 신호
  → POST /auth/step-up 성공 → last_sensitive_auth_at 갱신 → 원 요청 재개
```

★ **두 경로의 처리가 다르다**:
- **리소스 경로**(직접 `GET /accounts`) → `401 REAUTH_REQUIRED` → 클라이언트가 인터셉터에서
  처리하고 **원 요청을 재시도**
- **대화 경로** → 조회를 **실행하지 않고** 선제 신호를 내려보낸다. 인증 성공 후 클라이언트가
  **원래 발화를 재전송하지 않아도** 되도록 서버가 진행중 업무를 들고 있다가 이어서 처리한다

`AuthGatePort`로 `contract`에 노출해 `finance` 모듈이 쓴다.

---

## 6. SMS · OTP (`auth/sms`)

⚠️ **SOLAPI는 메시지를 보내기만 한다 — OTP 생성·저장·검증은 우리 서버 몫이다.**
`FR-C-AUTH-03`의 이름이 "SMS 인증 검증"이라 발송사가 검증까지 해주는 것으로 읽힐 수 있는데
아니다.

```
1. 서버가 6자리 코드 생성
2. 유효시간 3분 동안 보관 (userId+purpose 키)
3. SOLAPI로 발송 (동기, 타임아웃 5초)
4. POST /auth/sms/verify 에서 비교
5. 성공 시 ticket 발급 (300초) → 가입/로그인/계좌연동으로 이어짐
```

| 항목 | 값 |
|---|---|
| 호출 방식 | **동기** (`messageService.send(...)`) |
| 인증 | API key + secret (서버 보관) |
| 실패 처리 | 예외 기반 — 실패 메시지 목록을 받아 `502 UPSTREAM_ERROR`로 변환 |
| 재시도 | **없음.** 즉시 사용자에게 안내 — 기다리게 두지 않는다 |

### 6-1. `ticket`이 필요한 이유
SMS 검증과 가입/로그인이 **별개 요청**인데 그 사이에 "이 번호는 방금 확인됐다"를 이어줄
것이 필요하다. **전화번호를 다시 보내게 하면 검증을 건너뛴 가입이 가능해진다.**

### 6-2. ⚠️ 데모 우회로
`app.sms.bypass-code` — **데모 프로파일에서만** 기본으로 `000000`이 켜져 있다.
로컬은 기본이 빈 값이라 실제 SOLAPI로 발송한다(`application-local.yaml`).
운영 프로파일에서는 꺼진다. **실제 SOLAPI로 보내면 시연 기기로 문자를 받아야 하고 통신
상태에 데모가 걸린다.**

### 6-3. 🔲 발신번호 사전 등록 — **데모 전 필수 준비 작업**
SOLAPI는 등록된 발신번호로만 발송한다. **안 돼 있으면 회원가입부터 막혀 데모 전체가
불가능하다.**

---

## 7. 계좌 연동 온보딩 (`FR-S-AUTH-02`) — 오픈뱅킹 **단일 체계**

**금융 연동은 전부 오픈뱅킹 하나로 통일한다.** (마이데이터 서술은 전부 제거됨)

| 단계 | 오픈뱅킹 API | 무엇을 얻는가 | 쓰이는 기능 |
|---|---|---|---|
| ① **계좌 등록** | 계좌실명조회 | 등록 계좌의 잔액·거래내역 **조회** 권한 | `FR-S-FIN-01`, 일정 자동 감지 |
| ② **출금이체 동의** | (ARS·전자서명) | 등록 계좌에서 **출금해 이체할** 권한 | `FR-S-FIN-04~06` |

★ **두 단계를 하나의 흐름 안에서 연속으로 받되, 항목으로는 구분해 표시한다** —
사용자가 **"조회만 되는 줄 알았는데 돈이 나갔다"**고 느끼지 않게 하는 것이 실행 전 확인
원칙의 취지에 맞는다. **해커톤에서도 두 항목을 그대로 노출한다**(인증은 SMS로 대체되지만
화면 구성은 실 서비스와 동일).

`ACCOUNT_CONSENT`에 `consent_type`으로 두 row가 각각 생긴다.
**계좌 등록만 하고 출금동의는 안 한 상태**가 표현 가능하고, 그게 화면에서 "이 계좌는 보내기가
아직 안 되어 있어요"를 판단하는 근거다.

**재동의(`FR-S-AUTH-03`)가 필요한 것은 ②뿐이라, 만료되어도 조회는 계속 된다.**

### 7-1. ⚠️ 오픈뱅킹으로 안 되는 것
오픈뱅킹은 **은행 계좌** 체계다. `FR-S-FIN-02`(카드)·`FR-S-FIN-03`(보험)은 범위 밖이고
실 서비스는 카드사·보험사 별도 연동이 필요하다. 해커톤은 목데이터라 무관하지만,
**실현가능성을 설명할 때는 "이 둘은 별도 제휴가 전제"라고 정직하게 말하는 편이 낫다.**

### 7-2. 해커톤 대체
`CERT_AUTH`가 충족 불가라 ①②가 모두 **SMS 인증(`PHONE_VERIFY`)으로 대체 실행**된다.
`POST /accounts/link`가 `ticket`을 받는 이유가 이것이다.

---

## 8. ★ 재시도 정책 — 전부 무제한

| 대상 | 정책 |
|---|---|
| PIN 오입력 | **제한 없음. 계정을 잠그지 않는다** |
| SMS 인증번호 오입력 | **제한 없음** |
| 생체 실패 | PIN으로 폴백 |

> **PIN 잠금을 두지 않기로 했다.** 실 서비스라면 성립하지 않지만 해커톤에서는
> (a) 전부 목데이터라 자산 위험이 없고 (b) 잠금·해제·복구 흐름을 만들면 화면과 상태가 늘고
> (c) **시연 도중 잠기면 데모가 중단된다.**
> 결과적으로 **모든 인증 재시도가 `NFR-ACC-01`로 일관 정리되어 접근성 원칙에 예외가 없다.**

구현 시:
- `AUTH_FAILED`(401)를 반환하되 **실패 카운트를 세지 않는다.**
- 문구에 잠금 안내를 넣지 않는다 ("번호가 맞지 않아요. 다시 눌러 주세요.").
- 단, `interface_outcome.attempt_count`에는 **몇 번 만에 통과했는지**를 기록한다
  (재시도가 무제한이라 이 값에 의미가 있고, CHN-02의 재시도 신호와 같은 값을 가리킨다).

---

## 9. 구현 체크리스트

- [x] 회원가입 ADDRESS에 시연용 고정 거주지 좌표 저장 (#75, 실제 지오코딩은 후속 전환)

### #46 SMS 새 기기 로그인 구현 상태

- `POST /api/v1/auth/login/sms`: LOGIN ticket을 한 번 소비하고 ticket의 전화번호로 기존 사용자를 조회한다.
- 새 기기는 등록하고, 같은 사용자 기기는 유지하며, 다른 사용자 소유 기기는 거부한다.
- 회원가입과 동일한 세션 발급 서비스를 사용하고 `next_step: PIN_SETUP`을 반환한다.
- `account_linked`는 finance 미구현으로 합의된 임시 값 `false`를 반환한다.
  TODO: 금융 모듈 구현 후 contract 포트를 합의·추가하여 실제 계좌 연동 여부를 연결한다.
  그전에는 클라이언트가 계좌 연동 안내로 이동할 수 있다.

- [ ] `SecurityFilterChain` 최종 적용 — STATELESS, CSRF off, 공개 API만 permitAll, 나머지 authenticated
- [x] `AuthenticationEntryPoint` — 401을 공통 에러 형식으로
- [x] `JwtAuthenticationFilter` — JJWT 검증 + `X-Device-Id` 검증
- [ ] JWT 필터를 Security 체인에 등록하고 서블릿 필터 중복 등록 방지
- [ ] 전체 인증 흐름에서 Access Token·X-Device-Id·SecurityContext·공통 401 통합 검증
- [x] `BCryptPasswordEncoder` 빈 + PIN 4자리 등록·로그인 (#49)
- [ ] OTP 생성·보관(3분)·검증 + `ticket`(300초)
- [ ] SOLAPI 동기 발송 + `502 UPSTREAM_ERROR` 변환 + **bypass-code 프로파일 분기**
- [x] Refresh rotation + 로그아웃 `revoked_at` (#60)
- [x] `AuthGatePort` 구현 (설정 기반 5분 판정 + 정확히 5분부터 재인증 요구) (#62)
- [x] `POST /auth/step-up` PIN·생체 재인증 + credential/기기 시각 동시 갱신 (#62)
- [x] 목적별 공용 생체 challenge 발급(60초·32바이트·1회용) (#62)
- [ ] `ActionHandler` 구현 — `SELF_AUTH`, `PHONE_VERIFY` (`failure_mode='sync_4xx'` — 실패 시 예외)
- [x] 생체 credential 등록·해제 + challenge 발급(60초) + Android Keystore 공개키 서명 검증 (#55)
- [ ] 계좌 연동 2단계 동의 → `ACCOUNT_CONSENT` 2 row
- [x] **재인증 실패 카운트와 잠금 상태를 생성하지 않음** (#62)

---

## 10. 구현에서 확정된 것 (2026-09-07)

이슈 19·32 작업에서 코드로 확정됐는데 문서에 없던 것들이다.
**와이어에 나가는 것(전화번호 형식·재발송 에러 코드·SOLAPI 실패 구분·`X-Device-Id`)은
`ieum-spec/shared/04-endpoints.md` 1-1절로 올렸다.** 여기는 서버 내부 쪽만 적는다.

### 10-1. 인증 영속 구조 (`V301`·`V303`)

| 항목 | 확정 |
|---|---|
| `USER` 물리명 | `"user"` — PostgreSQL 예약어라 SQL·JPA 양쪽에서 인용한 소문자 이름 |
| 문자열 컬럼 | 길이 제한 없이 `TEXT`. 명세가 길이를 정하지 않았다 |
| UNIQUE | 전화번호 · Access Token 해시 · Refresh Token 해시 각각 |
| credential 중복 | `UNIQUE(device_id, credential_type)` — 기기당 타입별 한 행 |
| 소유자 정합성 | credential·session의 사용자와 기기 소유자가 일치하도록 **복합 FK**로 검증 |
| 토큰 저장 | 원문을 저장하지 않는다. **SHA-256 해시**만 저장 |
| `expires_at` | **Refresh Token 만료 시각**이다. Access Token 만료는 JWT claim으로 검증 |
| NULL 허용 | `last_used_at`, `last_sensitive_auth_at` — 최초 인증 전 상태 |
| 삭제 | **자동 CASCADE를 쓰지 않는다.** 사용자·기기 삭제 흐름에서 명시적으로 처리 |
| 생체 공개키 교체 | Android Keystore 키 무효화·재설치 시 기존 BIOMETRIC credential의 공개키를 교체한다 |
| PIN | 호출자가 BCrypt로 변환한 값만 엔티티에 전달한다 (엔티티가 해싱하지 않는다) |

🔲 `USER.representative_account_id` — 대상 테이블(ACCOUNT)이 아직 없어 FK 미적용.
   생성 후 새 레인 C 마이그레이션에서 추가한다.
   (`home_address_id`는 `V303`에서 `address` 테이블과 함께 FK가 걸렸다.)
🔲 `conversation_session.user_id` FK — 기존 데이터·테스트 fixture를 먼저 맞춘 뒤 추가한다.

### 10-2. SMS 인증번호 — 서버 내부 판단

- **OTP·ticket은 인메모리다** (`ConcurrentHashMap` + 주입받은 `Clock`). 소유 테이블이 없다.
- **nurigo SDK에 타임아웃 설정 API가 없다.** SDK가 내부에서 만드는 `OkHttpClient`에 손댈 수
  없어 `SolapiClient`가 별도 스레드에서 호출하고 `Future.get(app.sms.timeout)`으로 바깥에서
  시간을 강제한다.
- **`bypass-code`가 설정돼 있으면 실제 발송만 생략한다.** OTP 자체는 평소처럼 생성·저장하고,
  `verify()`에서 실제 코드와 bypass 코드를 둘 다 허용한다.
- **전역 `@RestControllerAdvice`가 아직 없어**(`backend/01-architecture.md` 7절, `common/`
  소유자 미지정) `SmsController`에 로컬 `@ExceptionHandler(ApiException.class)`를 뒀다.
  전역 advice가 생기면 지운다. 같은 이유로 Bean Validation(`@Valid`)을 쓰지 않고
  `SmsService`가 `ApiException`으로 직접 던진다.

