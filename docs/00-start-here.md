# 00. 여기서 시작 — 읽는 순서와 빠른 참조

이 폴더는 **구현 컨텍스트**다. 팀 합의본(요구사항·화면·대화·ERD·API 전체)은 노션
[이음 서비스 명세](https://app.notion.com/p/3d421aaa2bcb81eebbbfd6e4f98aa30a)에 있고,
여기에는 백엔드를 짜는 데 필요한 것을 **자족적으로** 옮겨 두었다. 둘이 어긋나면 노션이 우선이다.

## 규칙 3가지
1. **명세에 없는 것을 지어내지 않는다.** `🔲`는 아직 안 정해진 것 — 물어보거나 TODO.
2. **모든 수치는 `07-constants.md` ↔ `application.yaml`의 `app.*`** 한 곳에서 온다.
3. **`contract/`는 Day 0에 동결.** 변경은 세 명이 같이 있는 자리에서만.

## 읽는 순서

### 전원 (30분)
`01-product-context.md` → `02-glossary-and-ids.md` → `03-api-contract.md` → `09-policies.md` → `backend/01-architecture.md` → `backend/02-contract.md`

### 레인별 첫 문서
| 레인 | 담당 | 첫 문서 | 곁에 둘 것 |
|---|---|---|---|
| **A** 대화·인지 | `conversation/`, `nlu/` | `backend/04-conversation-pipeline.md` | `04-endpoints.md`(C절·D절), `05-next-data-schemas.md` |
| **B** 판정·방문·일정 | `channel/`, `visit/`, `schedule/` | `backend/07-channel-visit-schedule.md` | `06-domain-rules.md`, `07-constants.md` |
| **C** 인증·금융 | `auth/`, `finance/` | `backend/05-auth.md`, `backend/06-finance.md` | `04-endpoints.md`(A·B절), `03-api-contract.md` 인증·에러 |

그다음 `backend/03-database.md`(자기 레인 테이블) → `backend/08-seed-config-ops.md`(시드·설정) → `backend/09-build-order.md`(Day 0 → 병렬 → 통합 지점 2개 → 완료 기준).

## "이 값 뭐였지" 빠른 참조

| 알고 싶은 것 | 볼 곳 |
|---|---|
| 숫자 (타임아웃·임계값·한도·점수·가중치) | `07-constants.md` · `application.yaml` `app.*` |
| 이 API 요청/응답 | `04-endpoints.md` |
| `next`로 무엇을 내려보내나 (`action`/`state`, `voice_confirm`) | `05-next-data-schemas.md` |
| 상태값·enum·action ID·에러 코드 | `02-glossary-and-ids.md` |
| 채널 판정·개인화 점수·방문 최적화 규칙 | `06-domain-rules.md` |
| 이거 진짜 만드나, 목인가 | `08-scope-and-mocks.md` |
| 이 동작에 확인/인증이 필요한가 | `09-policies.md`, `backend/05-auth.md` |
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
