# 00. 여기서 시작한다 (백엔드)

이 폴더는 **백엔드 전용** 구현 컨텍스트다(`backend/`).
두 저장소가 공유하는 계약 — 용어·엔드포인트·`next` 스키마·상수·도메인 규칙·정책 — 은
**이 저장소에 없다.** 정본 저장소
[`ieum-spec`](https://github.com/kb-algorithm-study/ieum-spec)의 `shared/`에 있다.

```bash
./scripts/spec.sh     # ./ieum-spec 에 클론하거나 최신으로 당겨온다
```

`./ieum-spec`은 `.gitignore` 대상이고 **자체 `.git`을 가진 별도 저장소**다 — 여기서 명세를
고치면 부모 커밋엔 안 들어가고, 그 디렉터리에서 따로 브랜치·PR을 만들어야 남는다.
읽기만 할 거면 [GitHub](https://github.com/kb-algorithm-study/ieum-spec)에서 봐도 된다.

> **왜 사본을 안 두나** — 예전에는 `01`~`09`를 두 저장소에 복사해 뒀는데, 서로 다른 값을
> 들고 갈라졌다(생체 challenge 포맷·회원가입 본문·화면 개수). 사본이 없으면 갈라질 수 없다.
>
> ⚠️ 여기서 말하는 `shared/`는 이 저장소의 Java 패키지 `com.kbieum.backend.contract`와
> 다른 것이다. 전자는 문서, 후자는 코드다.

## 규칙 4가지
1. **명세에 없는 것을 지어내지 않는다.** `🔲`는 아직 안 정해진 것 — 물어보거나 TODO.
2. **모든 수치는 `ieum-spec/shared/07-constants.md` ↔ `application.yaml`의 `app.*`** 한 곳에서 온다.
3. **계약값을 이 저장소 문서에 옮겨 적지 않는다.** 숫자·와이어 포맷·enum·경로는 링크만 한다 —
   옮겨 적는 순간 드리프트가 돌아온다. 명세를 바꿔야 하면 `ieum-spec`에 PR을 연다.
4. **Java `contract/` 패키지는 Day 0에 동결.** 변경은 세 명이 같이 있는 자리에서만.

## 읽는 순서

### 전원 (30분)
`ieum-spec/shared/01-product-context.md` → `02-glossary-and-ids.md` → `03-api-contract.md`
→ `09-policies.md` → `backend/01-architecture.md` → `backend/02-contract.md`

### 레인별 첫 문서
| 레인 | 담당 | 첫 문서 | 곁에 둘 것 |
|---|---|---|---|
| **A** 대화·인지 | `conversation/`, `nlu/` | `backend/04-conversation-pipeline.md` | `ieum-spec/shared/04-endpoints.md`(3·3-B절), `05-next-data-schemas.md` |
| **B** 판정·방문·일정 | `channel/`, `visit/`, `schedule/` | `backend/07-channel-visit-schedule.md` | `backend/10-channel-visit-rules.md`, `ieum-spec/shared/07-constants.md` |
| **C** 인증·금융 | `auth/`, `finance/` | `backend/05-auth.md`, `backend/06-finance.md` | `ieum-spec/shared/04-endpoints.md`(1·2절), `03-api-contract.md` 인증·에러 |

그다음 `backend/03-database.md`(자기 레인 테이블) → `backend/08-seed-config-ops.md`(시드·설정)
→ `backend/09-build-order.md`(Day 0 → 병렬 → 통합 지점 2개 → 완료 기준).

## "이 값 뭐였지" 빠른 참조

| 알고 싶은 것 | 볼 곳 |
|---|---|
| 숫자 (타임아웃·임계값·한도·점수·가중치) | `ieum-spec/shared/07-constants.md` · `application.yaml` `app.*` |
| 이 API 요청/응답 | `ieum-spec/shared/04-endpoints.md` |
| `next`로 무엇을 내려보내나 (`action`/`state`, `voice_confirm`) | `ieum-spec/shared/05-next-data-schemas.md` |
| 상태값·enum·action ID·에러 코드 | `ieum-spec/shared/02-glossary-and-ids.md` |
| 채널 판정·개인화 점수·방문 최적화 규칙 | `backend/10-channel-visit-rules.md` |
| 업무유형 마스터·필드 키·action 프로토콜 | `ieum-spec/shared/06-actions-and-fields.md` |
| 이거 진짜 만드나, 목인가 | `ieum-spec/shared/08-scope-and-mocks.md` |
| 이 동작에 확인/인증이 필요한가 | `ieum-spec/shared/09-policies.md` · `backend/05-auth.md` |
| 왜 그렇게 정했나 (설계 근거·ERD 상세) | `ieum-spec/notion/` — 원고 27k줄 |
| 이 테이블 컬럼 | `backend/03-database.md` |
| 시드에 무엇이 들어가나 | `backend/08-seed-config-ops.md` |
| LLM 프롬프트·출력 스키마 | `backend/04-conversation-pipeline.md` |
| 무엇부터 짜나 | `backend/09-build-order.md` |

## 전제 (한 줄씩)
- 액터는 시니어 하나뿐. 권한 분기 없음.
- STT는 온디바이스 — 서버는 텍스트만 받는다.
- 화면 전환은 서버가 `next`로 지시한다.
- 계좌·거래·카드·보험은 전부 목데이터. 실제 외부 호출은 OpenAI·Typecast·SOLAPI·FCM.
- 인증 재시도 무제한, PIN 잠금 없음. 속도 목표 없음(대기 피드백만).
- 업무 진행 중 마이크는 닫힌다. 예외는 `voice_confirm` action(일정 등록·수정)의 예/아니오뿐.
- 모든 업무 단계는 `ACTION_MASTER` row를 갖는다. `feasible='N'`(대면)이면 와이어에 안 나가고 VISIT-02로 간다.
