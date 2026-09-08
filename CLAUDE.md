# CLAUDE.md — ieum-api-server 코딩 에이전트 진입점

이음(고령층 AI 음성 금융 말벗) 백엔드. Spring Boot 4.1.1 · Java 21 · PostgreSQL 18 · Spring AI 2.0.1. 루트 패키지 `com.kbieum.backend`.

## 가장 먼저 읽을 것
0. `./scripts/spec.sh` — 명세 정본(`../ieum-spec`)을 가져온다. **공통 계약은 이 저장소에 없다.**
1. `docs/00-start-here.md` — 읽는 순서와 빠른 참조
2. 담당 레인 문서 (`docs/backend/04` 대화 / `05`·`06` 인증·금융 / `07` 판정·방문·일정)
3. 곁에 둘 것: `ieum-spec/shared/04-endpoints.md`(요청/응답), `docs/backend/10-channel-visit-rules.md`(판정 규칙), `ieum-spec/shared/06-actions-and-fields.md`(action·필드), `ieum-spec/shared/07-constants.md`(모든 수치), `docs/backend/03-database.md`(테이블)

⚠️ 문서의 `ieum-spec/shared/`와 코드의 `com.kbieum.backend.contract` 패키지는 다른 것이다.

## 절대 규칙
- **명세에 없는 것을 지어내지 않는다.** `🔲` 표시는 아직 안 정해진 것이다 — 값을 정해서 구현하지 말고 물어보거나 TODO로 남긴다.
- **모든 수치는 `application.yaml`의 `app.*` 한 곳에서 온다.** 코드에 상수를 흩뿌리지 않는다(`ieum-spec/shared/07-constants.md`와 1:1).
- **`contract/`는 동결 상태다.** 인터페이스·record·enum 변경은 사람 확인 없이 하지 않는다. 로직을 넣지 않는다.
- **모듈 간 수평 의존 금지.** 모든 모듈은 `contract`에만 의존한다(예외: `conversation → nlu`). 다른 모듈의 엔티티를 JPA 연관관계로 걸지 않는다(`String userId`). 다른 모듈 테이블을 직접 조회하지 않는다 — 포트를 추가한다.
- **Flyway**: 레인별 대역 A `V1xx` / B `V2xx` / C `V3xx`. 이미 올라간 마이그레이션 파일은 수정하지 않는다. 시드에 날짜를 하드코딩하지 않는다.
- **에러 코드는 `contract/error/ErrorCode`만.** 새 코드를 만들지 않는다. 사용자에게 문구가 필요한 실패는 4xx가 아니라 대화 응답(`failure_mode: envelope`)이다.
- **인증 재시도 제한·PIN 잠금을 만들지 않는다**(NFR-ACC-01). 응답 속도 목표도 없다 — 대기 피드백만.
- **업무 진행 중(`next.kind == action`) 발화로 필드를 바꾸는 경로를 만들지 않는다.** `voice_confirm` action에서는 예/아니오만 받는다.
- 비밀값·`.env`·Firebase 키를 커밋하지 않는다. actuator는 `health`·`info` 외 열지 않는다.
- DTO·LLM 출력·값 객체는 `record`. Lombok은 엔티티·서비스의 `@Getter`·`@RequiredArgsConstructor`·`@Slf4j`에만. `@Data`·`@Setter` 금지.
- 컨트롤러는 각 모듈의 `api/`에 둔다. 최상위 `controller/`를 만들지 않는다.

## 작업 흐름
1. 담당 레인 문서에서 해당 절을 읽는다 → 2. 레인 브랜치에서 구현 → 3. `./gradlew test` → 4. PR (같은 레인 1명 확인). `contract`·`common/`·시드 파일을 건드리면 PR 설명에 명시한다.

## 명령어
```bash
docker compose up -d
./gradlew bootRun --args='--spring.profiles.active=local'
./gradlew test
./gradlew build
```

## 저장소 밖의 정본
명세 정본은 **[`ieum-spec`](https://github.com/kb-algorithm-study/ieum-spec)** 저장소다.
`shared/01`~`09`가 두 저장소 공통 계약, `notion/`이 설계 근거 원고(ERD·아키텍처·파이프라인 포함)다.
이 저장소는 **참조만** 한다 — 계약값을 여기 옮겨 적지 않는다.

명세를 바꿔야 하면 `ieum-spec`에 PR을 열고(`shared/`와 `notion/`을 같은 PR에서 함께 고친다),
머지된 뒤 이 저장소 코드를 맞춘다. 노션 페이지는 `notion/`의 배포본이라 늦어도 개발은 안 막힌다.
