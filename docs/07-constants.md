# 07. 상수 · 튜닝 파라미터 (단일 출처)

> **모든 수치가 여기서 온다. 다른 문서는 항목명으로만 참조한다.**

> ⚠️ **값의 성격**: 실측·사용자 조사 결과가 아니라 **동작하는 시스템을 만들기 위해 임의로
> 정한 초기값**이다. 근거는 적혀 있지만 검증된 값은 아니다.
> **코드에 상수를 흩뿌리지 말고 설정 한곳에 모아라** — 리허설에서 어색하면 이 표와 함께
> 한 번에 고칠 수 있어야 한다.
> - BE: `application.yml` (`app.*` 네임스페이스) → `@ConfigurationProperties`
> - FE: `lib/core/constants.dart` (+ 서버가 내려주는 값은 서버 것을 우선)

`쓰는 곳` 열: **BE** = 백엔드 / **FE** = 프론트엔드 / **양쪽** = 둘 다

---

## 1. action 난이도 · 기본 소요시간 — `ACTION_MASTER` 시드

난이도는 **"시니어가 이 동작을 얼마나 부담스러워하는가"** 0~10 스케일이다.
**기술적 복잡도가 아니라 고령 사용자의 체감 부담**이 기준이라 개발 난이도와 순서가 다르다.

**난이도는 두 층이다** — 값 하나를 채우는 부담(**필드 타입**)과 동작 자체의 부담
(**게이트 action**). 값을 채우는 것은 action이 아니라 필드이므로, 값 입력의 난이도도
필드 타입이 갖는다.

**필드 타입 난이도** (`ACTION_MASTER.field_schema[].type`)

| 타입 | 난이도 | 근거 |
|---|---:|---|
| `text` `ref` `money` `date` `time` `datetime` `enum` `account_no` | **1** | 값 하나를 넣는 최소 단위. 난이도 1의 기준점 |
| `place` | **2** | 장소를 확정해야 함 |
| `choice` | **3** | 목록을 훑고 비교해 고르기 — 시니어에게 가장 부담되는 조작 유형 |

**게이트 action 난이도** (`ACTION_MASTER.difficulty_weight`)

| action | 난이도 | `default_duration_sec` | 근거 |
|---|---:|---:|---|
| `SELF_AUTH` | **2** | 15 | PIN/생체는 앱 안에서 끝나고 이미 익숙 |
| `PHONE_VERIFY` | **5** | 60 | **앱을 벗어났다 돌아와야 함**(앱 전환 + 숫자 전사) |
| `E_SIGNATURE` | **7** | 40 | 미구현 (참고값) |
| `CERT_AUTH` | **8** | 120 | 미구현 (해커톤은 `PHONE_VERIFY`로 대체) |
| `VIDEO_CALL` | **9** | 180 | 미구현 |
| `PLACE_SEARCH` | **0** | 45 | 난이도는 `choice` 필드 쪽 3만 센다 (아래) |
| `family: TASK_STEP`인 action 전부 | **0** | — | 부담은 필드에서 나온다 |

⚠️ **컬럼 이름은 `default_duration_sec`이고 값의 단위는 초다.** 2절의 "예상 소요시간"
(지점에서 실제로 걸리는 시간, `TASK_STEP.expected_duration_min`)과 **다른 값**이다.

⚠️ **`PLACE_SEARCH`는 게이트이면서 필드가 `choice` 하나다** — 난이도는 필드 쪽 3만 센다
(`difficulty_weight = 0`). 이중 계산 방지.

**업무별 전체 난이도** — 공식: `Σ(필수 필드 개수) + Σ(필수 필드 타입 난이도) + Σ(게이트 난이도)`

★ **`domain = 'FIN'`인 업무만 계산 대상이다** (`docs/06-domain-rules.md` 1-0절). LIFE 업무는
채널 판정도 점수 계산도 하지 않으므로 이 표에 없다.

★ **선택 필드(`required: false`)는 세지 않는다** — 안 채워도 진행되는 값이 부담으로 잡히면
안 된다. FIN에서는 `FIN-01~03`의 계좌 필드(대표계좌 지정 시 생략)가 여기 해당한다.

| 업무 | 필수 필드 | 게이트 | 전체 난이도 | 이전 표 |
|---|---|---|---:|---|
| FIN-01~03 조회 | `ref`×0~1 | (사전 게이트만) | **0 또는 2** | ~~0~1~~ |
| FIN-04 송금 | `ref`+`money` | `SELF_AUTH` | 2+(1+1)+2 = **6** | 6 ✓ |
| FIN-05 공과금 | `ref`+`money` | `SELF_AUTH` | **6** | 6 ✓ |
| FIN-06 자동이체 | `ref`+`money`+`enum` | `SELF_AUTH` | 3+(1+1+1)+2 = **8** | 8 ✓ |
| FIN-07 통장재발급 1단계 | (없음) | `SELF_AUTH` | 0+0+2 = **2** | 2 ✓ |
| FIN-11 즐겨찾기 | `text`+`account_no` | (없음) | 2+(1+1) = **4** | ~~1~2~~ |
| FIN-12 대표계좌 | `ref` | (없음) | **2** | ~~1~2~~ |
| FIN-13 예약취소 | `ref` | (없음) | **2** | ~~1~2~~ |

⚠️ **위 표는 공식대로 계산한 값이다.** 손으로 적은 값과 어긋나면 공식이 맞다 —
`Σ(필수 필드 개수) + Σ(필수 필드 타입 난이도) + Σ(게이트 난이도)`.

**CHN-02에 미치는 영향** (`난이도 × 1.5` 감점):

| 업무 | 감점 변화 | 비고 |
|---|---|---|
| **FIN-04 송금** | −9.0 → **−9.0** | ★ **변화 없음 — 데모 시나리오 전부 무사** |
| FIN-11 즐겨찾기 | −3.0 → −6.0 | 3점 어려워짐 |
| FIN-01~03 조회 | −1.5 → −3.0 | 슬롯이 있을 때만 |

⚠️ **LIFE 업무는 이 표에 없다.** 일정을 등록하다 *"지점에서 도움받으시겠어요?"*가 뜨는 일을
막는 것은 난이도 값이 아니라 **도메인 게이트**다 (`docs/06-domain-rules.md` 1-0절) — 애초에 점수를
계산하지 않는다. 난이도를 낮춰서 막으려 하면 임계값이 조금만 움직여도 다시 새어 나온다.

쓰는 곳: **BE** (`channel` 모듈)

---

## 2. 방문 소요시간 · 예약 슬롯 구성

1절의 "기본 소요시간"이 **앱 안 조작 시간(초)**인 반면, 이건 **지점에서 실제로 걸리는
시간(분)** — 예약 슬롯 몇 칸을 잡을지 계산에 쓴다.

| 대면 단계 | 예상 소요시간 | 필요 슬롯 칸 |
|---|---:|---:|
| FIN-07 단계2 — 통장 실물 수령 | 10분 | 1 |
| FIN-08 — 예금만기/상속·신탁 상담 | 30분 | 1 |
| FIN-09 — 대출 상담 | 45분 | **2** |
| FIN-10 — 신규 보험 가입 상담 | 30분 | 1 |

> ⚠️ 필요 슬롯 칸이 2 이상인 예약(FIN-09)을 어떻게 저장·확보·복원하는지는 스키마
> 문제라 `docs/backend/03-database.md` 4절(`RESERVATION_SLOT`)과
> `docs/backend/07-channel-visit-schedule.md` 5-4·6-3절 참고.

**슬롯 구성 (`ORG_WEEKLY_SCHEDULE`)**

| 항목 | 값 |
|---|---|
| `slot_unit_minutes` | **30** |
| `capacity_per_slot` | **2** |
| 영업 요일 / 시간 | **월~금 09:00~16:00** (점심 12:00~13:00 제외) |
| 하루 슬롯 수 | **12칸** |
| 슬롯 사전 생성 범위 | 배치가 매일 새벽 **향후 4주치** 생성 |

쓰는 곳: **BE** (`visit` 모듈, 시드 + 슬롯 생성 배치)

---

## 3. CHN-02 개인화 점수

구현 설정 대응: `app.channel.min-score=0`, `max-score=100`, `max-static-score=70`은 아래 공식의 범위다.
필드 타입 난이도는 `app.channel.difficulty.field-weights.<type>`으로 바인딩한다
(`account_no`의 설정 키는 `account-no`). 값은 1절 표와 같으며, 게이트 난이도는
`ACTION_MASTER.difficulty_weight`에서 판정 입력으로 전달한다.

```
score = 30(기본) + 정적프로필(0~70) + 실시간신호(감점) − 업무난이도 × 1.5
        → 0~100 clamp
임계값: 55
```

| 항목 | 값 |
|---|---:|
| 기본점수 | **+30** |
| 임계값 | **55** |
| 과거 성공률 배점 | 0~30 (`success_rate × 30`), **이력 없으면 22** |
| 누적 숙련도 배점 | 0~30 = 가입경과일(30일↑=8) + 총완료(20건↑=12) + 최근30일빈도(10회↑=10) |
| 보호자 개입 배점 | 0~10 (0회=10 / 1회=5 / 2회↑=0) — **해커톤은 항상 10 고정** |
| 재시도·재확인 1회 | **−6** |
| 혼란 표현 1회 | **−8** |
| 도움 요청 1회 | **−8** |
| 업무 난이도 계수 | **× 1.5** |

쓰는 곳: **BE** (`channel/rule`)

---

## 4. 시연용 페르소나 (정적 프로필 하드코딩)

| | A — 박정순 | B — 김순자 | C — 이말녀 |
|---|---|---|---|
| 전화번호 (시드) | `01011110001` | `01011110002` | `01011110003` |
| `signup_date` | 180일 전 | 60일 전 | 3일 전 |
| `total_completed_tasks` | 42 | 9 | 0 |
| `recent_30d_frequency` | 14 | 4 | 1 |
| 송금 `success_rate` | 0.90 | 0.60 | (이력 없음 → 22점) |
| **송금 시작 점수** | **86** | **61** | **58** |
| 데모 | 시나리오 2·3·4·5 | **3-B (대면 전환)** | 예비 |

쓰는 곳: **BE** (시드)

---

## 5. VISIT-03 방문 최적화 임계값

| 항목 | 값 | 근거 |
|---|---|---|
| **"같은 날"의 기준** | 당일 00:00~23:59 **+ 두 방문 시각 간격 4시간 이내** | 자정 기준만 쓰면 "오전 9시 병원, 오후 5시 은행"도 묶여 "가는 길에"가 무의미해짐 |
| **"가까운 지점" 거리 임계값** | **반경 1.5km** | 도보/짧은 이동으로 이어붙일 수 있는 범위 |
| **제안 조건** | 후보 지점이 **현재 초안 지점보다 가까울 때만** | 더 나아지지 않는 변경은 제안하지 않음 |
| **"해당일 마지막 가용 슬롯"** | 영업 종료 **30분 전까지**의 슬롯 중 가장 늦은 것 | 마감 직전 슬롯은 실제 처리가 어려움 |
| **후보 여러 개일 때 "최선"** | ① 거리 가까운 순 → ② 시각 간격 짧은 순 → ③ 지점 ID 오름차순 | 거리가 "가는 길에"의 본질 |
| **거리 계산 방식** | **Haversine 직선거리** | 해커톤 범위. 실 서비스는 이동시간 기반 |

쓰는 곳: **BE** (`visit`)

---

## 6. 세션 · 성능 · 타임아웃 ★ FE·BE 둘 다 본다

| 항목 | 값 | 쓰는 곳 | 비고 |
|---|---|---|---|
| **세션 유휴 TTL** | **30분** | BE | 초과 시 세션 `ended`, pending 큐 폐기 |
| **응답 폴링 주기** | **500ms** | 양쪽 | 서버가 `poll_after_ms`로 내려보냄 → **FE는 서버 값을 쓴다** |
| **폴링 최대 대기** | **30초** | FE | 초과 시 클라이언트가 중단 + 재시도 안내 |
| **대기 피드백 시작** | **1.5초** | FE | 침묵이 고장으로 읽히기 전에 반응 (`NFR-PERF-02`) |
| **STT 발화 종료 판정** | 무음 **2초** | FE | 저속 발화를 끊지 않도록 넉넉히 |
| **STT 신뢰도 하한** | **0.5** 미만이면 인식 실패 | FE | 인식기가 신뢰도를 안 주면 결과 유무로만 판정 |
| **인식 실패 → 터치 입력 안내** | **연속 3회** | FE | `NFR-ACC-01`. 판정 주체는 클라이언트 |
| **LLM 타임아웃** | **8초** | BE | 턴당 1회 호출. 실패 시 잡담 분기 폴백 |
| **LLM 재시도** | **1회** | BE | Spring AI retry 설정으로 (코드에 루프 넣지 않음) |
| **의도 후보 `confidence` 임계값** | **0.7** | BE | 이상=확정적 발화 / 미만=막연한 발화로 되물음. **폐기 기준 아님** |
| **LLM에 넣는 최근 대화** | **3턴** | BE | 재사용되는 정보는 DB에서 조회되므로 길 필요 없음 |
| **TTS 타임아웃 (Typecast)** | **5초** | BE | 실패 시 `audio_url: null` |
| **TTS 출력 포맷** | **MP3** | BE | 전송량 때문에 (WAV도 지원하나) |
| **TTS 말하기 속도** | **기본보다 느리게** (🔲 실값 리허설) | BE | `NFR-ACC-01` 대상층 |
| **TTS 오디오 파일 수명** | **30분** | BE | 세션 TTL과 동일. 만료 시 404 |
| **SMS 발송 타임아웃 (SOLAPI)** | **5초** | BE | 실패 시 재시도 없이 즉시 안내 |

> **서버 STT 타임아웃 항목은 없다** — 인식은 기기에서 끝나고 서버는 텍스트부터 받는다.
> 그만큼 2초 예산이 LLM+TTS 두 호출에만 쓰인다.

---

## 7. 인증 · 세션

| 항목 | 값 | 쓰는 곳 |
|---|---|---|
| Access Token 유효기간 | **30분** | 양쪽 |
| Refresh Token 유효기간 | **14일** | 양쪽 |
| 민감정보 접근 게이트 | **5분** | BE |
| SMS 인증번호 유효시간 | **3분** (180초) | BE |
| SMS 재발송 대기 | **30초** (`resend_after_sec`) | 양쪽 |
| 생체 challenge 유효시간 | **60초** | 양쪽 |
| `ticket` 유효시간 | **300초** | BE |
| SMS 인증번호 재입력 | **제한 없음** | 양쪽 |
| **PIN 오입력 재시도** | **제한 없음 — 잠금 정책을 두지 않는다** | 양쪽 |

> ⚠️ **PIN 잠금을 두지 않기로 했다.** 실 서비스라면 성립하지 않는 선택이지만 해커톤에서는
> (a) 전부 목데이터라 자산 위험이 없고 (b) 잠금·해제·복구 흐름을 만들면 화면과 상태가 늘고
> (c) **시연 도중 잠기면 데모가 중단된다.**
> 결과적으로 모든 인증 재시도가 `NFR-ACC-01`로 일관 정리되어 **접근성 원칙에 예외가 없다.**
> 실 서비스 전환 시 반드시 다시 넣어야 할 항목.

---

## 8. 알림 (LIFE-02)

| 항목 | 값 |
|---|---|
| 발송 수단 | **FCM 푸시** (보호자 SMS 알림과는 별개 채널) |
| **금융 일정** (연금·카드값·공과금·만기·상환·보험료) | **1일 전 09:00** + **당일 09:00** |
| **개인 일정** (병원·생일·경조사) | **당일 09:00**, 시각이 등록돼 있으면 **1시간 전** 추가 |
| 알림 탭 시 이동 | `S-SCHEDULE-DETAIL` (`/schedules/:id`) |
| 중복 발송 방지 | `SCHEDULE_NOTIFICATION` 발송 이력 row로 확인 |

쓰는 곳: **BE** (`schedule/notify`), **FE** (딥링크)

---

## 9. 거래 한도 · 실행 타임아웃

오픈뱅킹 자체 한도와 **별개로 서비스 자체 한도**를 둔다 — 음성으로 금액을 받는 서비스라
오인식·오조작의 상한이 필요하다.

| 항목 | 값 | 근거 |
|---|---|---|
| **1회 이체 한도** | **1,000,000원** (100만원) | 시니어 일상 송금 범위를 넉넉히 덮으면서 오인식으로 큰 금액이 나가는 것을 막는 선 |
| **1일 이체 한도** | **3,000,000원** (300만원) | 1회 한도의 3배 |
| 초과 시 처리 | 대화 응답 + 대면 전환 제안으로 이어질 수 있음 | "나눠서 보내시거나 지점에서 도와드릴 수 있어요" |
| **출금이체 API 타임아웃** | **10초** | 초과 시 `unknown` — **실패로 간주하지 않는다** |
| `unknown` 즉시 재조회 | **1회 (5초 후)** | 거래내역조회로 성공 여부 확정 시도 |
| 계좌실명조회 타임아웃 | **5초** | 실패 시 수취인 확정 단계에서 되묻기 |

> **한도는 데모 안전장치이기도 하다** — 리허설 중 금액을 잘못 말해도 100만원을 넘지 않는다.

쓰는 곳: **BE** (`finance/transfer`)

---

## 10. FE 전용 — 접근성 · 레이아웃 (`NFR-ACC-02`)

| 항목 | 값 |
|---|---|
| 본문 최소 | **18sp** |
| 버튼 라벨 | **20sp** |
| 주요 수치 (금액·날짜) | **24sp 이상** |
| 터치 타깃 최소 | **56dp** (Material 기본 48dp보다 크게) |
| 명도 대비 | **4.5:1 이상** |
| `MediaQuery.textScaler` | **막지 않는다** — 대신 모든 텍스트에 `maxLines`·`overflow`, `Column`은 스크롤 가능하게 |

쓰는 곳: **FE** (`app/theme.dart`)

---

## 11. 값을 고칠 때 함께 확인할 곳

| 값 | 영향받는 것 |
|---|---|
| 인터페이스 난이도 | CHN-01 전체 난이도 → **CHN-02 시작 점수 → 페르소나 검산표(3-1)** |
| CHN-02 가중치·임계값 | **시나리오 3-B가 성립하는지** (B가 2~3턴 안에 47점) |
| 페르소나 시드 값 | 같음 |
| VISIT-03 임계값 | **시나리오 5가 성립하는지** (병원 좌표가 B지점 반경 1.5km 내) |
| 세션 TTL·폴링 | FE 폴링 루프, `S-VISIT-PACKAGE`의 초안 대기 |
| 인증 값 | 로그인 흐름 전체 |
| 슬롯 구성 | 예약 가능 여부 판정, 슬롯 생성 배치 |

---

## 12. ★ `application.yaml` 대응표 — 이 표의 값이 설정 키 하나하나로 들어간다

**코드에 상수를 흩뿌리지 않는다.** 위 값들은 전부 `app.*` 네임스페이스의 설정 키로만
존재하고, `@ConfigurationProperties`로 주입한다. 리허설에서 값을 고칠 때 **이 표와
`src/main/resources/application.yaml` 두 곳만** 보면 된다.

| 설정 키 | 값 | 이 문서의 근거 | 쓰는 모듈 |
|---|---|---|---|
| `app.session.ttl` | `30m` | 6절 세션 유휴 TTL | `conversation/session` |
| `app.session.poll-after-ms` | `500` | 6절 응답 폴링 주기 | `conversation/api` |
| `app.gate.sensitive-auth-sec` | `300` | 7절 민감정보 접근 게이트 5분 | `auth/gate` |
| `app.auth.access-token-ttl` | `30m` | 7절 | `auth/session` |
| `app.auth.refresh-token-ttl` | `14d` | 7절 | `auth/session` |
| `app.auth.biometric-challenge-ttl` | `60s` | 7절 | `auth/credential` |
| `app.auth.ticket-ttl` | `300s` | 7절 | `auth/sms` |
| `app.sms.bypass-code` | `"000000"` | `docs/08-scope-and-mocks.md` 4절 (local·demo 전용) | `auth/sms` |
| `app.sms.code-ttl` | `180s` | 7절 SMS 인증번호 유효시간 | `auth/sms` |
| `app.sms.resend-after-sec` | `30` | 7절 | `auth/sms` |
| `app.sms.timeout` | `5s` | 6절 SOLAPI 발송 타임아웃 | `auth/sms` |
| `app.sms.sender-number` | `${SOLAPI_SENDER_NUMBER}` | `docs/backend/05-auth.md` 6-3절 | `auth/sms` |
| `app.llm.timeout` | `8s` | 6절 LLM 타임아웃 | `nlu/llm` |
| `app.llm.max-retries` | `1` | 6절 LLM 재시도 | `nlu/llm` |
| `app.llm.recent-turns` | `3` | 6절 LLM에 넣는 최근 대화 | `nlu/llm` |
| `app.llm.confidence-threshold` | `0.7` | 6절 의도 후보 `confidence` 임계값 | `conversation/turn` |
| `app.tts.timeout` | `5s` | 6절 TTS 타임아웃 | `conversation/tts` |
| `app.tts.format` | `mp3` | 6절 TTS 출력 포맷 | `conversation/tts` |
| `app.tts.audio-ttl` | `30m` | 6절 TTS 오디오 파일 수명 | `conversation/tts` |
| `app.tts.storage-path` | `./tts-audio` | `docs/08-scope-and-mocks.md` 5절 (로컬 파일시스템) | `conversation/tts` |
| `app.tts.speed` | 🔲 **미정** — 리허설에서 정한다 | 6절 "기본보다 느리게" | `conversation/tts` |
| `app.channel.min-score` / `max-score` | `0` / `100` | 3절 점수 범위 | `channel/rule` |
| `app.channel.max-static-score` | `70` | 3절 정적 프로필 범위 | `channel/rule` |
| `app.channel.difficulty.field-weights.{text,ref,money,date,time,datetime,enum,account-no}` | 각 `1` | 1절 필드 타입 난이도 | `channel/rule` |
| `app.channel.difficulty.field-weights.place` / `choice` | `2` / `3` | 1절 필드 타입 난이도 | `channel/rule` |
| `app.channel.base-score` | `30` | 3절 기본점수 | `channel/rule` |
| `app.channel.threshold` | `55` | 3절 임계값 | `channel/rule` |
| `app.channel.no-history-success-score` | `22` | 3절 이력 없을 때 성공률 배점 | `channel/rule` |
| `app.channel.retry-penalty` | `6` | 3절 재시도·재확인 1회 | `channel/rule` |
| `app.channel.confusion-penalty` | `8` | 3절 혼란 표현 1회 | `channel/rule` |
| `app.channel.help-penalty` | `8` | 3절 도움 요청 1회 | `channel/rule` |
| `app.channel.difficulty-factor` | `1.5` | 3절 업무 난이도 계수 | `channel/rule` |
| `app.channel.guardian-score` | `10` | 3절 보호자 개입 배점 (해커톤 고정) | `channel/rule` |
| `app.visit.same-day-gap-hours` | `4` | 5절 "같은 날" 기준 | `visit/reservation` |
| `app.visit.nearby-radius-m` | `1500` | 5절 "가까운 지점" 거리 임계값 | `visit/reservation` |
| `app.visit.last-slot-margin-min` | `30` | 5절 "해당일 마지막 가용 슬롯" | `visit/reservation` |
| `app.visit.slot-unit-minutes` | `30` | 2절 `slot_unit_minutes` | `visit/organization` |
| `app.visit.capacity-per-slot` | `2` | 2절 `capacity_per_slot` | `visit/organization` |
| `app.visit.slot-generation-weeks` | `4` | 2절 슬롯 사전 생성 범위 | `visit/organization` |
| `app.transfer.per-transaction-limit` | `1000000` | 9절 1회 이체 한도 | `finance/transfer` |
| `app.transfer.daily-limit` | `3000000` | 9절 1일 이체 한도 | `finance/transfer` |
| `app.transfer.execute-timeout` | `10s` | 9절 출금이체 API 타임아웃 | `finance/transfer` |
| `app.transfer.unknown-recheck-delay` | `5s` | 9절 `unknown` 즉시 재조회 | `finance/transfer` |
| `app.transfer.name-inquiry-timeout` | `5s` | 9절 계좌실명조회 타임아웃 | `finance/transfer` |
| `app.notify.daily-send-at` | `09:00` | 8절 알림 발송 시각 | `schedule/notify` |
| `app.notify.financial-lead-days` | `1` | 8절 금융 일정: 1일 전 + 당일 | `schedule/notify` |
| `app.notify.personal-lead-minutes` | `60` | 8절 개인 일정: 시각이 있으면 1시간 전 추가 | `schedule/notify` |
| `app.seed.hospital-schedule` | `false` | `docs/backend/08-seed-config-ops.md` 5절 — 시나리오 1 실패 대비 플래그. 🔲 키 이름은 제안값 | `channel/master` (시드) |
| `app.finance.mock.failure-mode` | `none` | `docs/08-scope-and-mocks.md` 3-1절 — 목 어댑터 실패 주입. 🔲 키 이름은 제안값 | `finance/adapter` |

**FE가 쓰는 값(10절 접근성, 폴링 최대 대기 30초, STT 무음 2초·신뢰도 0.5·연속 3회)은
이 파일에 없다.** 프론트엔드 저장소의 상수 파일이 소유한다. `poll_after_ms`만은 **서버가
응답으로 내려보내고 FE가 그 값을 쓴다.**
