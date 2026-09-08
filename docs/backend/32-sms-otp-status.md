# 이슈 32 SMS 인증번호 발급·검증 구현 메모

> **이 문서는 작업 기록이다 — 명세가 아니다.** 여기서 확정된 명세는 옮겼다:
> - 전화번호 형식·재발송 에러 코드·SOLAPI 실패 구분·`X-Device-Id`
>   → `ieum-spec/shared/04-endpoints.md` 1-1절 (**와이어 계약이라 앱도 본다**)
> - 서버 내부 판단(인메모리 저장·SDK 타임아웃 우회·bypass-code 동작·전역 advice 부재)
>   → `backend/05-auth.md` 10-2절
>
> 아래는 그날 무엇을 왜 그렇게 했는지의 기록으로 남긴다.

이 문서는 팀 명세를 대체하지 않는다. 2026-09-07 작업에서 SMS 인증번호(OTP)
발급·검증의 세부 조건을 확정한 결과와, 명세에 명시되지 않아 직접 판단한 지점을 기록한다.

## 구현 범위

- `POST /auth/sms/send`, `POST /auth/sms/verify` (ieum-spec/shared/04-endpoints.md 1-1절).
- OTP 생성·3분 보관·검증은 서버가 하고 SOLAPI(`net.nurigo:sdk`)는 발송만 한다.
- `app.sms.bypass-code`(local·demo 프로파일)로 실제 발송 없이 고정 코드를 통과시킨다.
- 검증 성공 시 `ticket`(300초) 발급 — 소비(가입/로그인에서 재검증)는 다음 이슈 몫이다.
- OTP·ticket 모두 인메모리(`ConcurrentHashMap` + 주입받은 `Clock`) — 소유 테이블 없음.

## 명세에 없어 직접 판단한 지점

- **재발송을 너무 일찍 요청(30초 이내)했을 때의 에러 코드**: 전용 코드가
  `ErrorCode`에 없어 `VALIDATION_ERROR`(400)로 처리했다 — "클라이언트가 재발송
  버튼을 너무 일찍 눌렀다"는 클라이언트 쪽 오류로 분류했다. 새 에러 코드는 만들지
  않았다.
- **SOLAPI 타임아웃(5초) vs 그 외 실패**: 엔드포인트 문서는 `502 UPSTREAM_ERROR`만
  적혀 있지만, `ErrorCode`에 이미 `UPSTREAM_TIMEOUT`(504)이 "위(OpenAI·Typecast·
  SOLAPI)의 타임아웃"으로 정의돼 있어 타임아웃만 여기로, 그 외 SOLAPI 실패(발신번호
  미등록·잘못된 요청 등)는 `UPSTREAM_ERROR`(502)로 나눴다.
- **nurigo SDK는 타임아웃을 설정하는 API가 없다** — SDK가 내부에서 만드는
  `OkHttpClient`에 손댈 방법이 없어, `SolapiClient`가 별도 스레드에서 호출하고
  `Future.get(app.sms.timeout)`으로 바깥에서 시간을 강제한다.
- **`X-Device-Id` 헤더**: 문서상 이 구간(가입 전)도 필수이지만, 기기 등록 자체가
  가입 시점에야 생기고 검증 로직(JWT 필터)은 다음 이슈로 미뤘다. 이번 이슈에서는
  헤더를 받아 로그에만 남기고 별도 검증은 하지 않는다 — `ConversationController`가
  이미 같은 방식을 쓰고 있다.
- **전화번호 형식**: 정확한 정규식이 명세에 없어 `01[0-9]{8,9}`(한국 휴대폰 최소
  형식)만 확인한다. 더 엄격한 검증이 필요하면 다음 이슈에서 조정한다.
- **bypass-code 활성 시 send()의 동작**: "실제 SOLAPI로 보내면 데모가 통신
  상태에 걸린다"(docs/backend/05-auth.md 6-2절)는 문장을 "bypass-code가 설정돼
  있으면 실제 발송을 생략한다"로 해석했다. OTP 자체는 평소처럼 생성·저장하고,
  verify()에서 실제 코드와 bypass 코드 둘 다 허용한다.
- **`common/`의 전역 `@RestControllerAdvice`가 아직 없다**(소유자 미지정,
  docs/backend/01-architecture.md 7절) — `ActionController`와 같은 임시방편으로
  `SmsController`에 로컬 `@ExceptionHandler(ApiException.class)`를 뒀다. 전역
  advice가 생기면 지운다.
- Bean Validation(`@Valid`)을 쓰지 않았다 — 전역 advice가 없는 상태에서 검증
  실패가 우리 에러 형식으로 안 나가기 때문에, 형식 검증은 `SmsService`가
  `ApiException`으로 직접 던진다.

## 검증

`./gradlew test --tests "com.kbieum.backend.auth.sms.*"` — 20개 테스트 전부 통과
(순수 단위 테스트라 Docker 불필요). 전체 `./gradlew test`는 이 환경에 Docker가
없어 Testcontainers 기반 기존 테스트(`AuthPersistenceTest` 등)가 컨텍스트 로딩
단계에서 실패한다 — 이번 변경과 무관한 환경 제약이다.
