# 이슈 19 인증 영속 구조 구현 메모

이 문서는 팀 ERD를 대체하지 않는다. 2026-09-07 작업에서 사용자가 미확정 조건은
TODO로 남기고 구현하도록 확인했다. 아래 항목이 해결되기 전 이슈 전체 완료로 간주하지 않는다.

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

- 🔲 전화번호·기기별 인증수단·토큰 해시 UNIQUE: 합의 전 추가하지 않았다.
  조회 반환형도 유일성을 가정하지 않는 List다. 서비스가 임의로 첫 결과를 인증에 쓰면 안 된다.
- 🔲 `last_used_at`, `last_sensitive_auth_at`: 최초 인증 전 상태를 위해 임시 NULL 허용.
- 🔲 `expires_at`: Access/Refresh 중 무엇의 만료인지 합의 필요. 컬럼을 임의로 추가하지 않았다.
- 🔲 토큰 해시 알고리즘: 이번 영속 구조에서 결정하지 않는다. 테스트의 SHA-256은 fixture다.
- 🔲 `representative_account_id` / `home_address_id`: 대상 테이블이 아직 없어 실제 FK 미적용.
  ACCOUNT/ADDRESS 생성 후 새 레인 C 마이그레이션에서 추가해야 한다.
- 🔲 기존 `conversation_session.user_id` FK: 기존 데이터·테스트 fixture를 먼저 맞추고 추가한다.
- 🔲 사용자·기기 소유자 일치 검증: 개별 FK는 각 행의 존재만 보장한다.
  후속 인증 서비스는 사용자와 기기의 소유 관계를 검사해야 한다.
- 🔲 키 교체·재등록과 삭제 정책은 별도 합의 필요. CASCADE를 임의로 추가하지 않았다.
- 생체인증 전체 명세 변경은 별도 작업에서 관리한다. 기존 `05-auth.md`의
  서명 검증 생략 설명을 이번 공개키 저장 구현의 최종 인증 정책으로 해석하지 않는다.

## 검증

`./gradlew test`와 `./gradlew build`를 실행한다. DB 통합 테스트에는 Docker가 필요하다.
Hibernate `validate` 통과만으로 모든 제약조건이 검증되는 것은 아니다.
적용된 V301은 수정하지 않고 후속 변경을 새 버전으로 작성한다.

2026-09-07 검증 결과: `gradlew.bat test build` 성공. 전체 63개 테스트 중
인증 영속 테스트 13개가 통과했다. Testcontainers PostgreSQL에서 V301 적용 및
Hibernate `ddl-auto=validate` 기동을 확인했다.
