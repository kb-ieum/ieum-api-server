# CLAUDE.md — ieum-api-server 코딩 에이전트 진입점

이음(고령층 AI 음성 금융 말벗) 백엔드. Spring Boot 4.1.1 · Java 21 · PostgreSQL 18 · Spring AI 2.0.1. 루트 패키지 `com.kbieum.backend`.

## 가장 먼저 읽을 것
0. `./scripts/spec.sh` — 명세 정본을 `./ieum-spec` 로 받는다. **공통 계약은 이 저장소에 없다.**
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

## ★ 공통 명세는 `ieum-spec/`에 있다 (반드시 읽을 것)

`ieum-spec/shared/01`~`09`가 두 저장소 **공통 계약의 정본**이다 — 용어·엔드포인트·`next`
스키마·상수·action 프로토콜·정책. **이 저장소에는 사본이 없다.** 없으면 받아온다:

```bash
./scripts/spec.sh        # ./ieum-spec 에 클론·갱신 (.gitignore 대상)
```

**작업 전**: 건드리는 영역의 `ieum-spec/shared/` 해당 절을 먼저 읽는다.

**작업 중 계약이 틀렸거나 빠진 것을 발견하면 — 그냥 넘어가지 않는다:**

1. 기본은 **코드·문서를 명세에 맞춘다.**
2. 명세 쪽이 틀렸다고 판단되면 **혼자 고치지 않는다.** 사용자에게 무엇이 어떻게 어긋났는지
   알리고 확인을 받는다.
3. 명세를 고치는 게 맞으면 `kb-algorithm-study/ieum-spec`에 **이슈**를 연다 —
   무엇이 / `shared/` 어느 파일 어느 절이 / 왜 / 반대편 저장소에 어떤 영향이 있는지.
4. 이어서 **PR**을 연다. `ieum-spec/`은 자체 저장소라 그 안에서 브랜치를 판다:
   ```bash
   cd ieum-spec && git switch -c fix/<무엇>
   # shared/ 수정 후
   git commit && git push -u origin HEAD && gh pr create
   ```
   PR 본문에 이 저장소의 관련 이슈·PR을 링크한다.
5. 값이 바뀌었으면 `ieum-spec/notion-pages.md`에서 해당 노션 페이지도 확인한다.
   같은 값이 노션에 적혀 있으면 사용자에게 알린다 — git 밖이라 자동으로 안 잡힌다.

**절대 하지 않는 것**: `ieum-spec/shared/`의 숫자·와이어 포맷·enum·경로를 이 저장소의
문서나 코드 주석에 **옮겨 적기.** 링크만 한다 — 옮겨 적는 순간 드리프트가 돌아온다.

> ⚠️ `ieum-spec/`은 `.gitignore` 대상이라 `git clean -xdf`에 통째로 날아간다.
> **거기서 고친 것은 그 자리에서 커밋·푸시한다.** 다시 받는 건 `./scripts/spec.sh` 한 줄.
