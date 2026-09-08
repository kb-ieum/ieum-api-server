# BE 01. 아키텍처 개요 · 패키지 · 의존 규칙

> 이 문서가 서술하는 것이 이 저장소의 실제 구조다. 루트 패키지는 **`com.kbieum.backend`**.

## 1. 기술 스택 (실제 `build.gradle`과 1:1)

| 항목 | 선택 | 비고 |
|---|---|---|
| JDK | **Java 21** (LTS, toolchain) | record·pattern matching을 LLM 출력 스키마에 씀 |
| 프레임워크 | **Spring Boot 4.1.1** (Spring Framework 7) | |
| DB | **PostgreSQL 18** | `compose.yaml` |
| 웹 | `spring-boot-starter-webmvc` | ★ Boot 4에서 `-web`이 아니라 `-webmvc` |
| HTTP 클라이언트 | `spring-boot-starter-restclient` | Typecast 호출 |
| 보안 | `spring-boot-starter-security` | JWT 필터 하나 (`docs/backend/05-auth.md`) |
| 운영 | `spring-boot-starter-actuator` | **`health`·`info`만** 노출 |
| 영속 | `spring-boot-starter-data-jpa` + `org.postgresql:postgresql` | |
| 마이그레이션 | `spring-boot-starter-flyway` + `flyway-database-postgresql` | 레인별 버전 대역 분배 (`docs/backend/03-database.md`) |
| 검증 | `spring-boot-starter-validation` | 요청 DTO |
| LLM | **Spring AI 2.0.1** — `spring-ai-starter-model-openai` | 구조화 출력 (`docs/backend/04-conversation-pipeline.md`) |
| SMS | **SOLAPI Java SDK** `net.nurigo:sdk:4.3.2` | 동기 발송 |
| TTS | **Typecast REST** — `RestClient` | 전용 SDK 안 씀 |
| 푸시 | **Firebase Admin SDK** `com.google.firebase:firebase-admin:9.10.0` | |
| 토큰 | **JJWT** `io.jsonwebtoken:jjwt-api/impl/jackson:0.13.0` | api는 `implementation`, impl·jackson은 `runtimeOnly` |
| 보일러플레이트 | **Lombok** | 2절 규칙대로만 쓴다 |
| API 문서 | `springdoc-openapi-starter-webmvc-ui:3.1.0` | 🔲 Boot 4 호환 여부는 Day 0에 기동해서 확인 |
| 테스트 | JUnit 5 + `spring-boot-starter-test` + Testcontainers(`postgres:18`) | |

**선택 기준**: 해커톤 기간에 **배우면서 쓰지 않아도 되는 것**. 팀이 이미 익숙한 대안이
있으면 그쪽이 낫다 — 위는 "정해진 것이 없을 때의 기본값"이다.

### 1-1. ✅ Spring AI ↔ Boot 4 호환 — 확인됨

**Spring AI 2.0.1(GA)이 Spring Boot 4.1.1과 호환된다.** Day 0 확인 항목에서 빠졌다.
(`dependencyManagement`가 `spring-ai-bom:2.0.1`을 import한다.)

### 1-1-1. ★ Lombok 사용 규칙 (확정)

| 대상 | 방식 |
|---|---|
| DTO · LLM 출력 스키마 · 값 객체 · `contract`의 전부 | **`record`** |
| JPA 엔티티 · 서비스의 보일러플레이트 | **Lombok** — `@Getter`, `@RequiredArgsConstructor`, `@Slf4j`만 |
| `@Data` · `@Setter` · `@Builder` 남용 | **금지** |

엔티티에 setter를 열면 "어디서 값이 바뀌었는지"를 추적할 수 없다. 상태 변경은 의미 있는
이름의 메서드로 노출한다.

### 1-2. Actuator는 `health`·`info`만

```yaml
management.endpoints.web.exposure.include: health,info
```
`/actuator/health`만 `permitAll`. **나머지는 열지 않는다** — 데모 환경이 공개 IP에 뜰 수
있는데 `env`·`configprops`가 열려 있으면 **API 키가 그대로 보인다.**

---

## 2. 컴포넌트 구성

```
┌──────────────────────────────────────────────────────────┐
│ Flutter 앱 (시니어 전용)                                    │
│  · 온디바이스 STT → 서버로는 오디오가 아니라 텍스트만 전송    │
│  · action 신호 핸들러                                        │
└──────────────┬───────────────────────────────────────────┘
               │ HTTPS (REST + 폴링) · FCM 수신
               │ 요청 본문 = 발화 텍스트
┌──────────────▼───────────────────────────────────────────┐
│ Spring Boot 백엔드 (단일 애플리케이션, 패키지로만 모듈 분리)   │
│  ① conversation  세션·업무 대기열·턴 진행 (인메모리 세션 저장소)│
│  ② nlu           후처리 → LLM 파싱 → 의도 후보 + 잔여 텍스트   │
│  ③ channel       CHN-01/02 (순수 룰) · CHN-03 진행·신호       │
│  ④ visit         VISIT-02 초안 / 03 최적화 / 04 확정          │
│  ⑤ finance       조회 · 실행 · 목데이터 어댑터                 │
│  ⑥ auth          PIN·생체·SMS 검증, 토큰, 민감정보 게이트      │
│  ⑦ schedule      LIFE-01/02/04, 스케줄러 → FCM              │
└──────────────┬───────────────────────────────────────────┘
      ┌────────┼────────┬─────────┬─────────┐
      ▼        ▼        ▼         ▼         ▼
  Postgres  OpenAI  Typecast   SOLAPI     FCM
          (Spring AI) (TTS)     (SMS)    (푸시)
      (STT는 외부 API가 아니라 클라이언트 온디바이스 처리)
```

**모듈을 나눴지만 단일 애플리케이션이다** — 해커톤에 마이크로서비스로 쪼갤 이유가 없고,
5명이 한 저장소에서 병렬 작업하기에 패키지 경계만 명확하면 충분하다.
다만 **③④는 순수 계산 로직(외부 의존 없음)으로 유지**해 단위 테스트가 쉽도록 한다.

---

## 3. ★ 문제는 모듈 나누기가 아니라 "서로 부르지 못하게" 하기다

7개 모듈을 3명에게 나누는 것 자체는 쉽다. 문제는 **대화 오케스트레이터**다 — 모든 업무가
여기를 거치므로, 소박하게 짜면 누가 어떤 기능을 붙이든 이 파일을 열어야 한다.

```
❌ 소박한 구조 — 허브가 모든 도메인을 직접 안다
   conversation ──> finance
                ──> visit      (업무 추가 = 허브 수정 = 매번 충돌)
                ──> schedule

✅ 레지스트리 구조 — 허브는 인터페이스만 알고, 구현체가 자기를 등록한다
   conversation ──> ActionHandler (interface, contract에 있음)
                          ▲   ▲   ▲
              finance ────┘   │   └──── schedule
                            visit        (업무 추가 = 자기 패키지에 구현체 1개 추가)
```

Spring이 `List<ActionHandler>`를 주입해주므로 허브는 `supports()` 기준 맵으로 만들어
디스패치만 한다. **허브는 Day 0에 한 번 쓰고 거의 손대지 않는다.**

같은 원리를 반대 방향에도 — 업무 핸들러가 단계 완료를 알릴 때 `channel`을 직접 부르지 않고
`TaskProgressPort`(인터페이스)를 부른다.

**결과: 모든 모듈이 `contract` 하나에만 의존하고, 서로를 직접 의존하지 않는다.**

---

## 4. 의존 규칙

```
                        ┌─────────────┐
                        │  contract   │  인터페이스·DTO·값객체만. 로직 없음
                        └──────▲──────┘
        ┌──────────┬───────────┼───────────┬──────────┐
   conversation   nlu       channel      visit      auth
                            finance     schedule
```

| 규칙 | 내용 |
|---|---|
| **R1** | 모든 모듈은 `contract`에만 의존. **모듈 간 수평 의존 금지** |
| **R2** | `contract`는 어떤 모듈에도 의존하지 않고 로직을 갖지 않는다 (인터페이스·record·enum만) |
| **R3** | 예외는 **`conversation → nlu` 하나뿐.** 파싱 결과가 오케스트레이션의 직접 입력이라 포트로 감싸도 얻는 게 없다 |
| **R4** | **다른 모듈의 엔티티를 JPA 연관관계로 걸지 않는다** — `@ManyToOne User user`가 아니라 `String userId` |
| **R5** | 다른 모듈의 테이블을 직접 조회하지 않는다. 필요하면 `contract`에 조회 포트를 추가 |

> R1을 어기고 싶어지는 순간이 반드시 온다("이 값 하나만 바로 읽으면 되는데").
> **포트를 하나 추가하는 비용은 30분이고, 어기는 비용은 남은 기간 내내 두 사람이 같은
> 파일에서 만나는 것이다.**

### 4-1. R4의 구체 예시

```java
// ❌ finance가 auth의 엔티티를 컴파일 타임에 의존하게 된다
@ManyToOne private User user;

// ✅ 값으로만 참조 — 모듈 간 코드 의존 없음
@Column(name = "user_id") private String userId;
```

**DB에는 FK 제약을 그대로 걸어도 된다**(정합성은 지킨다).
**끊는 것은 자바 코드의 의존이지 데이터 모델의 관계가 아니다.**
조인이 필요하면 그 모듈 안에서 native query나 조회 포트를 쓴다 — 해커톤 규모에서 성능
문제는 생기지 않는다.

---

## 5. 패키지 구조

루트 패키지는 **`com.kbieum.backend`** (확정). 각 패키지에 `package-info.java`가 있고
거기에 그 패키지의 책임·소유 레인·소유 테이블·의존 규칙이 Javadoc으로 적혀 있다.

```
src/main/java/com/kbieum/backend/
├── contract/                    ★ Day 0에 셋이 함께 확정하고 동결 (docs/backend/02-contract.md)
│   ├── envelope/                  Envelope, NextDirective, DisplayItem, FieldView, TurnContext
│   ├── action/                    ActionHandler, ActionId(enum), ActionRequest, ActionOutcome
│   ├── port/                      TaskProgressPort, TurnResumePort,
│   │                              AuthGatePort, SchedulePort, ReservationDraftPort
│   ├── value/                     Money, ProgressId, ActionProgressId, StateId
│   └── error/                     ErrorCode (ieum-spec/shared/03-api-contract.md 6-3절 표와 1:1), ApiException
│
├── conversation/                레인 A
│   ├── api/                       대화 턴 POST, 폴링 GET, 세션 종료
│   ├── session/                   인메모리 세션·업무 대기열 (ConcurrentHashMap + TTL)
│   ├── turn/                      턴 진행, ActionHandler 디스패치, TurnResumePort 구현
│   ├── message/                   CONVERSATION_SESSION / CONVERSATION_MESSAGE
│   └── tts/                       Typecast 호출, audio_url 저장·서빙
│
├── nlu/                         레인 A
│   ├── postprocess/               용어사전·숫자/날짜 정규화
│   ├── llm/                       프롬프트 조립·호출·JSON 파싱
│   └── catalog/                   ACTION_MASTER에서 생성하는 LLM action 카탈로그  ← A 소유
│
├── channel/                     레인 B — 금융접근실패탐지시스템(FAFDS)
│   ├── rule/                      CHN-01 채널 판정, CHN-02 개인화 점수 (순수 룰)
│   ├── progress/                  CHN-03 진행 추적, TaskProgressPort 구현,
│   │                              TASK_INSTANCE / TASK_STEP_PROGRESS / ACTION_PROGRESS
│   └── master/                    TASK_TYPE / TASK_STEP / ACTION_MASTER 마스터·시드
│
├── visit/                       레인 B — 방문 최적화 시스템
│   ├── reservation/               VISIT-02/03/04, RESERVATION, 예약 API
│   ├── organization/              PLACE / ORGANIZATION / ORG_WEEKLY_SCHEDULE / ORG_SLOT
│   └── api/                       PLACE_SEARCH 결과 반환
│
├── schedule/                    레인 B
│   ├── life/                      LIFE-01/04, LIFE_SCHEDULE, 일정 API
│   └── notify/                    LIFE-02 스케줄러, FCM 발송, 디바이스 토큰 등록
│
├── auth/                        레인 C
│   ├── api/                       로그인·가입·토큰갱신·step-up. SELF_AUTH/PHONE_VERIFY ActionHandler
│   ├── user/                      USER, 가입 사용자
│   ├── device/                    DEVICE, 기기 등록·민감정보 재인증 시각
│   ├── credential/                PIN 해시·생체 공개키 (AUTH_CREDENTIAL)
│   ├── session/                   AUTH_SESSION, 토큰 발급·rotation
│   ├── gate/                      민감정보 게이트, AuthGatePort 구현
│   └── sms/                       SOLAPI 발송 + OTP 생성·보관·검증 (검증은 서버 몫)
│
├── finance/                     레인 C
│   ├── account/                   ACCOUNT / ACCOUNT_CONSENT / CARD / INSURANCE_POLICY
│   ├── inquiry/                   FIN-01~03 조회 핸들러
│   ├── transfer/                  FIN-04~06 실행, 검증 5단계, 멱등성
│   ├── adapter/                   TransferPort + MockTransferAdapter
│   └── preference/                FIN-11 즐겨찾기, FIN-12 대표계좌
│
└── common/                      공용 인프라 (예외 핸들러, 로깅, 설정) — 소유자 1명 지정
```

★ **`api/` 패키지를 모듈 안에 두는 것이 중요하다** — 컨트롤러를 최상위 `controller/`에
모으면 그 폴더가 세 명의 공용 충돌 지점이 된다.

### 5-1. 대화 응답을 반환하는 엔드포인트는 어디에 두나

**규칙: 엔드포인트는 검증 주체가 소유하고, 대화 응답 생성만 `TurnResumePort`로 A에 위임한다.**

```
GET/PATCH/POST /actions/{action_progress_id}[/fields|/complete|/help]
                                      → conversation/turn (A 소유) ─┐
   └ action_id로 검증 위임: SELF_AUTH·PHONE_VERIFY → auth (C)        ├─> TurnResumePort
                            PLACE_SEARCH          → visit (B)        │   (A 구현)
                            TASK_STEP 계열        → 각 도메인 핸들러   │
POST /conversations/messages          → conversation/api  (A 소유) ─┘
```

> ⚠️ **경로는 `ieum-spec/shared/04-endpoints.md`가 정답이다.** 대화 전송 경로에 세션 ID가 없고
> (`POST /conversations/messages`), action 완료 경로는 하나뿐이다.

검증 로직과 그 엔드포인트가 같은 모듈에 있으면 스키마를 바꿀 때 **한 사람만 움직인다.**

---

## 6. 레인 분배

### 레인 A — 대화·인지
| | |
|---|---|
| 패키지 | `conversation/`, `nlu/` |
| FR | `FR-S-CONV-01`, 파이프라인 전체 |
| 문서 | `04-conversation-pipeline.md`, `shared/03·04·05` |
| 외부 의존 | **OpenAI, Typecast** |
| 소유 테이블 | `CONVERSATION_SESSION`, `CONVERSATION_MESSAGE` |
| 특징 | FR 개수는 적지만 **반복 튜닝이 가장 많다.** 프롬프트는 리허설마다 고쳐야 한다 |

### 레인 B — 판정·방문·일정
| | |
|---|---|
| 패키지 | `channel/`, `visit/`, `schedule/` |
| FR | `FR-C-CHN-01~03`, `FR-C-VISIT-01~02`, `FR-S-VISIT-03~04`, `FR-S-LIFE-01/02/04`, `FR-S-FIN-13` |
| 문서 | `07-channel-visit-schedule.md`, `shared/06`, `shared/07` 1~5·8절 |
| 외부 의존 | FCM (지오코딩은 범위 밖 — 좌표 하드코딩) |
| 소유 테이블 | `TASK_*`, `ACTION_MASTER`, `ACTION_PROGRESS`, `PLACE`, `ORGANIZATION`, `ORG_*`, `RESERVATION`, `LIFE_SCHEDULE`, `SCHEDULE_NOTIFICATION`, `PERSONALIZATION_*` |
| 특징 | **발표의 차별점 두 개가 전부 여기 있다.** 순수 룰이라 단위 테스트로 검증하기 쉽다 |

### 레인 C — 인증·금융
| | |
|---|---|
| 패키지 | `auth/`, `finance/` |
| FR | `FR-C-AUTH-01~07`, `FR-S-AUTH-01~03`, `FR-S-FIN-01~06`, `11`, `12` |
| 문서 | `05-auth.md`, `06-finance.md`, `shared/03` 2·6·7절 |
| 외부 의존 | SOLAPI. 오픈뱅킹은 **어댑터 인터페이스만** |
| 소유 테이블 | `USER`, `DEVICE`, `AUTH_*`, `ACCOUNT*`, `TRANSACTION`, `CARD*`, `INSURANCE_POLICY`, `FAVORITE_RECIPIENT`, `AUTOTRANSFER_RULE` |
| 특징 | FR 개수가 가장 많지만 **대부분 정형화된 CRUD.** 어려운 곳은 멱등성·`unknown` 한 군데 |

### 왜 이렇게 잘랐나
- **A/B/C 사이에 실제 호출이 거의 없다.** A는 포트로만 B·C를 부르고, **B와 C는 서로를 전혀
  부르지 않는다.**
- **`schedule`을 B에 붙인 이유**: `FR-S-VISIT-03`이 `LIFE_SCHEDULE`의 장소를 읽는다. C에
  두면 레인 간 조회 포트가 하나 더 생긴다 — **문서가 이미 말해준 커플링을 경계선이 가로지르지
  않게** 맞췄다.
- **`channel`과 `visit`을 한 레인에**: 실행 순서가 이어져 있다(CHN-01이 "대면"이라고 판정한
  **직후에** VISIT-02가 시작). 두 사람에게 나누면 이 이음매가 곧 레인 경계가 된다.
- **`auth`와 `finance`를 묶은 이유**: 송금 검증 순서가 출금동의 확인 → … → `SELF_AUTH`
  요구로 끝난다. 인증과 실행이 한 흐름이라 같은 사람이 들고 있는 편이 낫다.

---

## 7. 충돌이 실제로 나는 자리와 예방 규칙

| 자리 | 규칙 |
|---|---|
| **DB 마이그레이션** | Flyway 버전을 레인별 대역으로 — **A: `V1xx` · B: `V2xx` · C: `V3xx`** |
| **`application.yml`** | 공통은 최소로, `application-{lane}.yml`로 분리해 `spring.config.import`로 합침 |
| **`contract`** | Day 0 동결. 변경은 **셋이 같이 있는 자리에서만** |
| **시드 데이터** | 마스터(`TASK_TYPE`/`ACTION_MASTER`/지점·슬롯)=**B**, 금융 목데이터=**C**, 페르소나=**B**. 파일도 레인별로 |
| **`ACTION_MASTER` 시드** | **A 소유** (LLM 카탈로그와 같은 출처). B는 `action_id`로 **읽기만** |
| **`common/`** | **소유자를 한 명으로 지정한다.** "공용이니 아무나"가 가장 잘 깨진다 |

**목데이터의 형태도 Day 0에 합의한다** — C가 만드는 계좌·거래 목데이터를 A는 문구 생성에,
B는 일정 자동 감지에 쓴다. 나중에 바꾸면 셋 다 영향받는다.

---

## 8. [시스템] 책임 분담 — 클라이언트 vs 백엔드

| 동작 | 클라이언트 | 백엔드 | 외부 |
|---|---|---|---|
| 음성 캡처·재생 | ✅ | | |
| **STT (음성→텍스트)** | ✅ **온디바이스** | | OS 인식기 |
| 인식 실패 판정·재시도·터치 전환 | ✅ | | |
| TTS | 재생만 | 호출 주체 | Typecast |
| 금융 도메인 후처리 | | ✅ | |
| 의도 파싱·잡담 분류 | | 호출 주체 | OpenAI |
| CHN-01/02 판정 | | ✅ (룰, 외부 의존 없음) | |
| CHN-03 신호 | 수신·결과 반환 | 발신·검증 | |
| PIN UI / 생체 프롬프트 | ✅ | 검증만 | OS 생체 API |
| 생체 개인키 보관 | ✅ (Secure Enclave/TEE) | 공개키만 | |
| SMS 발송 | | 호출 주체 | SOLAPI |
| **OTP 생성·저장·검증** | | ✅ **서버** | — |
| 계좌·거래 조회 | | ✅ (해커톤: 목) | (실: 오픈뱅킹) |
| 송금·납부 실행 | | ✅ (해커톤: 목) | (실: 오픈뱅킹) |
| 예약 초안·최적화 | | ✅ | (실: 지오코딩) |
| 예약 확정·슬롯 차감 | 신청 액션 | ✅ (트랜잭션) | |
| 일정 알림 발송 | 수신·표시 | 스케줄러 | FCM |
| 화면 전환·1차 유효성 검사 | ✅ | **최종 검증은 서버** | |

★ **원칙: 클라이언트는 업무에 관한 어떤 판정도 하지 않는다.** 화면 전환조차 서버가 보낸
신호에 따라 일어나며, 클라이언트의 1차 입력 검사는 편의일 뿐 서버가 항상 다시 검증한다.
**유일한 예외는 음성 인식 계층**(`ieum-spec/shared/08-scope-and-mocks.md` 7-1절).

---

## 9. 🔲 아직 정하지 않은 것
- 🔲 레인별 실제 담당자 배정 (A/B/C를 셋이 어떻게 나눌지)
- 🔲 `common/` 소유자 — **한 명을 지정한다.** "공용이니 아무나"가 가장 잘 깨진다
- 🔲 `springdoc-openapi 3.1.0`이 Boot 4.1.1에서 실제로 기동하는지 — Day 0에 `bootRun` 한 번
- 🔲 브랜치 전략 — 레인이 패키지 단위로 갈려 충돌이 드물어 `main` 직접 push도 가능한
  수준이지만, **통합 지점 전후로는 브랜치를 두는 편이 안전하다** (저장소 `README.md` 권장안 참고)

> 루트 패키지(`com.kbieum.backend`)·Lombok 사용 규칙·Spring AI 호환은 **전부 확정됐다.**
