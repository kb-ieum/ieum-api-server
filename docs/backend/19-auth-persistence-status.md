# 이슈 19 인증 영속 구조 구현 메모

> **이 문서는 작업 기록이다 — 명세가 아니다.** 여기서 확정된 명세는 옮겼다:
> - 테이블 제약·토큰 저장 방식·NULL 허용·삭제 정책 → `backend/05-auth.md` 10-1절
> - 생체 공개키 인코딩(X.509 DER Base64URL) → `ieum-spec/shared/04-endpoints.md` 1-3-1절
>
> 아래는 그날 무엇을 왜 그렇게 했는지의 기록으로 남긴다.

이 문서는 팀 ERD를 대체하지 않는다. 2026-09-07 작업에서 인증 영속 구조의 세부 조건을
확정한 결과와 아직 다른 테이블 작업을 기다리는 통합 항목을 기록한다.

## 구현 범위

- `V301__auth_tables.sql`: USER(물리명 `"user"`), DEVICE, AUTH_CREDENTIAL, AUTH_SESSION.
- 엔티티 4개, Repository 4개, CredentialType. 다른 모듈은 ID 값만 보관한다.
- PostgreSQL 예약어 USER는 SQL과 JPA 양쪽에서 인용한 소문자 이름을 사용한다.
- 명세가 문자열 길이를 정하지 않아 임의 길이 제한 없이 TEXT로 매핑했다.
- 문서에서 nullable로 표시한 컬럼과 아래 미확정 시각 외에는 NOT NULL을 적용했다.
- DB 내부 FK 5개와 PIN/BIOMETRIC 타입 제약을 적용했다.
- PIN은 호출자가 BCrypt로 변환한 값, 토큰은 호출자가 해시한 값만 전달한다.
  엔티티의 문자열 필드 자체가 암호 처리를 수행하거나 원문 입력을 판별하는 것은 아니다.
- 오늘의 Android Keystore 변경안에 맞춰 공개키 저장 형식은 X.509 DER의 padding 없는
  Base64URL이다. challenge와 signature, 개인키, 생체정보 컬럼은 추가하지 않는다.
- Repository 테스트에서 BCrypt 저장·검증, P-256 공개키 복원·서명 검증,
  토큰 해시와 폐기 시각 저장, 기기별 재인증, FK/PK/NOT NULL 등을 확인한다.
  JVM 키 쌍은 테스트용이며 Android Keystore 자체를 검증하지 않는다.

## 미확정 / 통합 작업

- 전화번호, Access Token 해시, Refresh Token 해시는 각각 UNIQUE로 확정했다.
- 기기당 credential type별 한 행만 허용한다: `UNIQUE(device_id, credential_type)`.
- credential/session의 사용자와 기기 소유자가 일치하도록 복합 FK로 검증한다.
- `last_used_at`, `last_sensitive_auth_at`은 최초 인증 전 상태를 위해 NULL을 허용한다.
- `expires_at`은 Refresh Token 만료 시각이다. Access Token 만료는 JWT claim으로 검증한다.
- 토큰 원문은 저장하지 않고 SHA-256 해시를 저장한다.
- 🔲 `representative_account_id` / `home_address_id`: 대상 테이블이 아직 없어 실제 FK 미적용.
  ACCOUNT/ADDRESS 생성 후 새 레인 C 마이그레이션에서 추가해야 한다.
- 🔲 기존 `conversation_session.user_id` FK: 기존 데이터·테스트 fixture를 먼저 맞추고 추가한다.
- Android Keystore 키 무효화·재설치 시 기존 BIOMETRIC credential의 공개키를 교체한다.
- 삭제는 자동 CASCADE를 사용하지 않는다. 사용자·기기 삭제 흐름에서 명시적으로 처리한다.
- #62에서 로그인·STEP_UP·SELF_AUTH 목적을 구분하는 60초·1회용 생체 challenge와
  P-256 `SHA256withECDSA` 서명 검증을 구현했다. challenge는 DB에 저장하지 않는다.
- #62에서 `AuthGatePort`의 설정 기반 최근 인증 판정과 PIN·생체 Step-up을 구현했다.
  인증 성공 시 credential의 `last_used_at`과 기기의 `last_sensitive_auth_at`을 같은
  트랜잭션에서 같은 시각으로 갱신하며, 실패 횟수와 잠금 상태는 저장하지 않는다.

## 검증

`./gradlew test`와 `./gradlew build`를 실행한다. DB 통합 테스트에는 Docker가 필요하다.
Hibernate `validate` 통과만으로 모든 제약조건이 검증되는 것은 아니다.
적용된 V301은 수정하지 않고 후속 변경을 새 버전으로 작성한다.

2026-09-07 검증 결과: `gradlew.bat test build` 성공. 전체 68개 테스트 중
인증 영속 테스트 18개가 통과했다. Testcontainers PostgreSQL에서 V301·V302 적용 및
Hibernate `ddl-auto=validate` 기동을 확인했다.
