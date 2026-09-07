# ieum-api-server — 이음 백엔드 API 서버

**이음**은 금융 소외지역 고령층을 위한 AI 음성 금융 말벗 앱(2026 KB IT's Your Life 해커톤, 팀 도크크)이다.
이 서버는 Flutter 앱이 보내는 **발화 텍스트**를 받아 금융 도메인 후처리 → LLM 파싱 → 채널 판정(비대면/대면) →
업무 실행(조회·송금·일정·예약)까지 처리하고, 다음에 앱이 무엇을 보여줘야 하는지(`next`)를 응답으로 돌려준다.
계좌·거래·카드·보험은 전부 목데이터이고, 실제로 외부를 호출하는 것은 **OpenAI · Typecast · SOLAPI · FCM** 넷뿐이다.

> 처음이라면 **`docs/00-start-here.md`** 부터. 코딩 에이전트는 **`CLAUDE.md`** 를 먼저 읽는다.
> 팀 수준의 명세(요구사항·화면·대화 설계·ERD·API)는 노션 **[이음 서비스 명세](https://app.notion.com/p/3d421aaa2bcb81eebbbfd6e4f98aa30a)** 에 있다.

## 기술 스택

| 항목 | 선택 |
|---|---|
| JDK / 빌드 | Java 21 (toolchain) / Gradle 9.7 (wrapper) |
| 프레임워크 | Spring Boot **4.1.1** (Spring Framework 7) — 웹 스타터는 `spring-boot-starter-webmvc` |
| DB | PostgreSQL **18** + Flyway (`spring-boot-starter-flyway` + `flyway-database-postgresql`) |
| LLM | Spring AI **2.0.1** (`spring-ai-starter-model-openai`, 구조화 출력) — Boot 4.1.1 호환 확인됨 |
| TTS | Typecast REST (`RestClient`) |
| SMS | SOLAPI Java SDK `net.nurigo:sdk:4.3.2` — 발송만. OTP 생성·검증은 서버 몫 |
| 푸시 | Firebase Admin SDK 9.10.0 (FCM) |
| 토큰 | JJWT 0.13.0 (Access 30분 / Refresh 14일, rotation) |
| 보안 | Spring Security — JWT 검증 필터 하나. 역할이 하나뿐이라 인가 규칙 없음 |
| 기타 | validation, actuator(`health`·`info`만), springdoc(🔲 Boot 4 기동 확인), Lombok, Testcontainers |

의존성 전체와 각 용도는 `build.gradle`의 주석에 있다.

## 로컬 실행

사전 준비: JDK 21, Docker.

```bash
cp .env.example .env            # 값 채우기 (OPENAI_API_KEY, SOLAPI_*, DB_PASSWORD, POSTGRES_PASSWORD …)
# 직접 작성한 .env를 현재 셸 환경변수로 읽는다 (공백 포함 값은 따옴표로 감싼다).
set -a
source .env
set +a
docker compose up -d            # PostgreSQL 18 (ieum/ieum, 5432)
./gradlew bootRun --args='--spring.profiles.active=local'
```

- 프로파일은 **반드시 지정**한다 — `local`(개발: SQL 로그, SMS 고정코드 `000000`) / `demo`(시연).
- Flyway가 스키마와 시드를 만든다. `ddl-auto=validate`라 Hibernate는 테이블을 건드리지 않는다.
  `docker compose down -v && docker compose up -d` 로 언제든 데모 상태로 복구된다.
- 실기기(Flutter)에서 붙을 때는 `localhost`가 아니라 **개발 머신의 IP**를 쓴다.
- 앱 인스턴스는 **1개**로 고정한다(세션 인메모리·TTS 오디오 로컬 파일).

### 환경변수

`.env.example`은 예시이고 `.env`는 Git에서 제외되는 로컬 파일이다. Spring Boot가 `.env`를
자동으로 읽지는 않으므로 위 명령이나 IDE의 실행 환경변수 설정으로 주입한다.
Docker Compose가 읽는 `.env`는 컨테이너 설정용이며 앱 프로세스에 자동 전달되지 않는다.
`DB_PASSWORD`와 `POSTGRES_PASSWORD`는 같게 설정한다.
선택 변수는 기본값을 사용하려면 빈 값으로 설정하지 말고 해당 줄을 주석 처리한다.

배포용 비밀값을 로컬 `.env`나 Git에 미리 넣을 필요는 없다. 배포 방식이 정해지면 서버의
환경변수/비밀 저장소에서 주입한다. GitHub Actions를 사용한다면 필요한 값은 해당 배포
Environment의 Secrets에 두고, 워크플로가 실제 실행 환경으로 전달하도록 구성한다.
현재 `compose.yaml`은 로컬 DB용이며 배포 워크플로·운영 프로파일은 아직 없다.
Firebase JSON은 서버의 저장소 밖 경로에 두거나 비밀 파일로 마운트하고
`FCM_CREDENTIALS_PATH`에는 그 경로를 지정한다. 이 변수의 실제 SDK 연결은 FCM 구현 시 추가한다.

테스트는 `.env`나 실제 OpenAI 키 없이 실행한다. `./gradlew test`는 Docker의 PostgreSQL 18
테스트 컨테이너를 사용하며, 판정 계산부만 검증하려면
`./gradlew test --tests 'com.kbieum.backend.channel.rule.*'`로 실행할 수 있다.

| 변수 | 용도 | 없으면 |
|---|---|---|
| `OPENAI_API_KEY` (`OPENAI_CHAT_MODEL` 선택) | LLM | 모든 대화 불가 |
| `TYPECAST_API_KEY` | TTS | 음성 없이 텍스트만(`audio_url: null`) |
| `SOLAPI_API_KEY` / `SOLAPI_API_SECRET` / `SOLAPI_SENDER_NUMBER` | SMS | 회원가입·로그인 불가 (발신번호는 **사전 등록** 필수) |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` / `POSTGRES_PASSWORD` | PostgreSQL | 기동 실패 |
| `FCM_CREDENTIALS_PATH` | Firebase 서비스 계정 JSON | 일정 알림 불가 |

모든 튜닝 수치(타임아웃·임계값·한도·점수)는 `application.yaml`의 `app.*` 한 곳에 있고 `docs/07-constants.md`와 1:1이다. 코드에 상수를 흩뿌리지 않는다.

## 패키지 구조와 레인

```
com.kbieum.backend
├── contract/      ★ Day 0에 동결. 인터페이스·record·enum만 (envelope · action · port · value · error)
├── conversation/  레인 A  세션·업무 대기열·턴 진행·TTS        (api · session · turn · message · tts)
├── nlu/           레인 A  후처리 → LLM 파싱 → 카탈로그          (postprocess · llm · catalog)
├── channel/       레인 B  금융접근실패탐지 CHN-01/02/03         (rule · progress · master)
├── visit/         레인 B  방문 최적화 VISIT-02/03/04            (reservation · organization · api)
├── schedule/      레인 B  생활 일정 LIFE-01/02/04 · FCM         (life · notify)
├── auth/          레인 C  PIN·생체·SMS·토큰·민감정보 게이트      (api · credential · session · gate · sms)
├── finance/       레인 C  조회·송금·목 어댑터·즐겨찾기           (account · inquiry · transfer · adapter · preference)
└── common/        공용 인프라 (예외 핸들러·설정) — 소유자 1명
```

각 패키지의 `package-info.java`에 책임·소유 테이블·의존 규칙이 적혀 있다. 컨트롤러는 최상위가 아니라 **각 모듈의 `api/`** 에 둔다.

### 의존 규칙 (어기면 리뷰에서 되돌린다)

- **R1** 모든 모듈은 `contract`에만 의존한다. 모듈 간 수평 의존 금지.
- **R2** `contract`는 로직을 갖지 않는다(인터페이스·record·enum만).
- **R3** 예외는 `conversation → nlu` 하나뿐.
- **R4** 다른 모듈의 엔티티를 JPA 연관관계로 걸지 않는다 — `@ManyToOne User`가 아니라 `String userId`. DB FK는 그대로 건다.
- **R5** 다른 모듈의 테이블을 직접 조회하지 않는다. 필요하면 `contract/port`에 포트를 추가한다.

허브(`conversation`)는 `ActionHandler` 인터페이스만 알고, 각 도메인이 구현체를 등록한다(`Map<ActionId, ActionHandler>` 디스패치).

### 코딩 규칙

- DTO·LLM 출력 스키마·값 객체는 `record`. Lombok은 엔티티·서비스의 `@Getter`·`@RequiredArgsConstructor`·`@Slf4j`에만. `@Data`·`@Setter` 금지.
- 에러 응답은 `contract/error/ErrorCode`의 코드만 쓴다(`docs/03-api-contract.md` 에러표와 1:1). 사용자 문구가 필요한 실패는 에러가 아니라 **대화 응답**이다.
- Flyway: 레인별 버전 대역 **A `V1xx` · B `V2xx` · C `V3xx`**, 올라간 파일은 수정하지 않는다. 시드는 마이그레이션에 포함하되 **날짜를 하드코딩하지 않는다**(`now()` 기준 상대값). 상세 `src/main/resources/db/migration/README.md`.
- 비밀값·`.env`·Firebase 키 커밋 금지. actuator는 `health`·`info` 외 노출 금지.
- 명세에 없는 것을 지어내지 않는다. `🔲`로 표시된 항목은 팀에 묻는다.

### 브랜치 · PR (권장)

레인이 패키지 단위로 갈려 충돌이 드물다. `main` 보호 + 레인별 브랜치(`lane-a/…`), PR은 같은 레인 1명 확인 후 머지. **통합 지점 ①·② 전후로는 반드시 브랜치**를 둔다(`docs/backend/09-build-order.md`). `contract` 변경은 세 명이 같이 있는 자리에서만.

## Day 0 체크리스트

- [ ] `./gradlew build` 통과 (springdoc이 Boot 4에서 안 뜨면 그 줄만 주석)
- [ ] `contract` 패키지 동결 — 인터페이스·DTO·`ActionId`·`ErrorCode` 셋이 확인
- [ ] FE와 `kActionRoutes`(action → 화면) · `next.data.voice_confirm` 합의
- [ ] SOLAPI 발신번호 사전 등록
- [ ] 목데이터 형태(계좌·거래) 합의 — C가 만들고 A(문구)·B(일정 감지)가 쓴다
- [ ] 레인별 담당자·`common/` 소유자 지정

## 문서

| 경로 | 내용 |
|---|---|
| `CLAUDE.md` / `AGENTS.md` | 코딩 에이전트 진입점·절대 규칙 |
| `docs/00-start-here.md` | 읽는 순서, 레인별 첫 문서, "이 값 뭐였지" 빠른 참조 |
| `docs/01~09-*.md` | 제품 컨텍스트 · 용어/ID · API 규약 · 엔드포인트 48개 · `next.data` 스키마 · 판정 규칙 · 상수 · 범위/목 · 정책 |
| `docs/backend/01~09-*.md` | 아키텍처 · contract · DB · 대화 파이프라인 · 인증 · 금융 · 판정/방문/일정 · 시드/설정 · 빌드 순서 |
| `docs/backend/10-be-b-api-plan.md` | B 담당 API 상세, 도메인 구현 순서, 현재 구현 범위 |
| 노션 | [이음 서비스 명세](https://app.notion.com/p/3d421aaa2bcb81eebbbfd6e4f98aa30a) — [9. API 명세](https://app.notion.com/p/3d421aaa2bcb819cb268e6487fb3320c) · [8. ERD](https://app.notion.com/p/3d421aaa2bcb81678c47d41dcb6b58ef) · [6. 아키텍처](https://app.notion.com/p/3d421aaa2bcb8116820cf4d3b1345dc2) · [7. 파이프라인](https://app.notion.com/p/3d421aaa2bcb81d3a113e1359f8ba657) · [3. 정책](https://app.notion.com/p/3d421aaa2bcb814eabbdc91b315ccb5d) · [10. 용어집](https://app.notion.com/p/3d421aaa2bcb81469c63db5cb594cae8) |

저장소 안의 `docs/`와 노션이 어긋나면 **노션이 팀의 합의본**이고, 이 저장소의 `docs/`를 맞춘 뒤 코드를 고친다.
