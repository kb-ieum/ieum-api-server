# Flyway 마이그레이션 규칙

이 폴더가 **DB 스키마와 시드의 단일 출처**다. `spring.jpa.hibernate.ddl-auto: validate`이므로
Hibernate는 테이블을 만들지 않는다 — 여기 없는 것은 존재하지 않는다.

## 1. ★ 레인별 버전 대역 — 같은 번호를 두 사람이 쓰는 사고를 원천 차단한다

| 레인 | 담당 패키지 | 버전 대역 |
|---|---|---|
| **A** | `conversation`, `nlu` | **`V1xx__*.sql`** |
| **B** | `channel`, `visit`, `schedule` | **`V2xx__*.sql`** |
| **C** | `auth`, `finance` | **`V3xx__*.sql`** |

자기 대역 안에서는 자유롭게 번호를 올린다. **남의 대역을 쓰지 않는다.**

```
V101__conversation_tables.sql          레인 A
V201__task_master_tables.sql           레인 B
V202__action_master_seed.sql           레인 B (⚠️ 아래 5절)
V301__auth_tables.sql                  레인 C
```

## 2. 파일명 규칙

```
V<번호>__<snake_case_설명>.sql
   ↑        ↑
   대역 안   밑줄 두 개(__)로 구분. 하나면 Flyway가 못 읽는다
```

- 설명은 **영문 소문자 스네이크**. 무엇을 만드는지 한눈에 보이게(`V201__task_master_tables.sql`).
- `R__`(repeatable)·`U__`(undo)는 쓰지 않는다. 해커톤 규모에서 얻는 게 없다.

## 3. ★ 시드도 마이그레이션에 포함한다

`docker compose down -v` 후 다시 띄우면 **데모가 그대로 복구돼야 한다.**
손으로 스크립트를 돌리는 방식은 **리허설 중에 반드시 사고가 난다.**

| 시드 | 소유 레인 | 내용 |
|---|---|---|
| 업무 마스터 (`TASK_TYPE`/`TASK_STEP`/`TASK_STEP_GATE`) | **B** | 업무유형 16종. ★ `FR-S-FIN-07`만 2단계 |
| `ACTION_MASTER` | **A** (B는 읽기만) | 게이트 6 + 업무 단계 17 |
| 지점·주간 스케줄 (`PLACE`/`ORGANIZATION`/`ORG_WEEKLY_SCHEDULE`) | **B** | 지점 3곳 (A: 거주지 최근접 / B: 병원 반경 1.5km / C: 대조군) |
| 페르소나 (`USER`/`PERSONALIZATION_PROFILE`/`TASK_TYPE_SUCCESS_RATE`) | **B** | 3명. ★ B의 시작 점수 61이 시나리오 3-B의 전제 |
| 금융 목데이터 (`ACCOUNT`/`TRANSACTION`/`CARD`/`INSURANCE_POLICY`/`FAVORITE_RECIPIENT`) | **C** | ★ "딸" 즐겨찾기가 시나리오 3의 전제 |
| `FR-S-FIN-14` 안내 콘텐츠 | **A** | 정적 콘텐츠 (RAG 미사용) |

`ORG_SLOT`은 **시드에 넣지 않는다** — `ORG_WEEKLY_SCHEDULE` 템플릿에서 향후 4주치를
생성하는 배치가 만든다.

## 4. ⚠️ 시드에 절대 날짜를 박지 않는다

**데모 당일에 과거가 된다.** 전부 기동 시점 기준 상대 날짜로 만든다.

| 데이터 | 규칙 |
|---|---|
| `TRANSACTION.transacted_at` | 오늘 −3일, −5일, −9일 |
| `CARD.payment_due_day` | 이번 달 남은 날 중 하나 |
| `INSURANCE_POLICY.next_payment_date` | 오늘 +19일 |
| `LIFE_SCHEDULE.event_date` | 오늘 이후 가장 가까운 화요일 |
| `ORG_SLOT` | 배치가 오늘부터 4주치 생성 |

`CURRENT_DATE` 기반 SQL로 넣거나 기동 시 `ApplicationRunner`에서 채운다.
**후자를 권장** — SQL로 요일 계산을 하면 읽기 어렵다.

## 5. 🚫 절대 하지 말 것

| 금지 | 이유 |
|---|---|
| **이미 적용된 파일을 수정** | Flyway 체크섬이 어긋나 다음 기동이 통째로 실패한다. **고칠 것이 있으면 새 번호로 추가한다.** |
| **빈 마이그레이션 파일을 자리표시로 만들기** | 나중에 내용을 채우면 위와 같은 사고가 난다. 그래서 이 폴더에는 지금 SQL 파일이 하나도 없다 |
| 남의 대역 번호 쓰기 | 같은 번호 충돌 = 머지할 때 한쪽이 반드시 이름을 바꿔야 한다 |
| 비밀값(API 키·실제 전화번호)을 SQL에 넣기 | 저장소에 커밋된다 |

> 체크섬이 이미 깨졌다면(로컬에서만) `docker compose down -v`로 밀고 다시 올리는 것이
> 가장 빠르다. 시드가 마이그레이션에 들어 있으므로 잃는 것이 없다.

## 6. 참고 문서

- 전체 스키마: `docs/backend/03-database.md`
- 시드 실값: `docs/backend/08-seed-config-ops.md`
- 값의 단일 출처: `ieum-spec/shared/07-constants.md`
