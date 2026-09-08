package com.kbieum.backend.contract.error;

/**
 * HTTP 에러 코드. ★ {@code ieum-spec/shared/03-api-contract.md} 6-3절 표와 <b>1:1</b>.
 * <b>임의로 추가하지 않는다.</b>
 *
 * <p>★ 원칙: <b>대화로 답할 수 있으면 에러가 아니다.</b> 잔액 부족·한도 초과·출금동의
 * 없음·수취인 못 찾음은 여기 없다 — 전부 대화 응답({@code message} + 다음 행동
 * {@code next})으로 답한다.
 */
public enum ErrorCode {

    /** 필수 필드 누락·형식 오류. 클라이언트 버그 — 일반 오류 문구. */
    VALIDATION_ERROR(400),
    /**
     * {@code POST /actions/{id}/complete}인데 필수 필드가 덜 찼다.
     * {@code detail}에 빈 키 목록을 싣고, 클라이언트는 그 필드로 포커스를 옮긴다.
     */
    FIELDS_INCOMPLETE(400),

    /** Access Token 만료 → 갱신 후 원 요청 자동 재시도. */
    TOKEN_EXPIRED(401),
    /** Refresh까지 만료 → 로그인 화면. */
    SESSION_EXPIRED(401),
    /**
     * 민감정보 게이트(5분) 초과 — <b>리소스 경로</b>에서만 에러다.
     * 대화 경로는 {@code next{kind:"state", id:"REAUTH_REQUIRED"}} 선제 신호로 나간다.
     */
    REAUTH_REQUIRED(401),
    /** {@code X-Device-Id} 누락/불일치. */
    DEVICE_NOT_REGISTERED(401),
    /**
     * PIN·생체·OTP 검증 실패.
     * ★ <b>재시도 무제한 — 계정을 잠그지 않고 실패 횟수를 세지도 않는다.</b>
     */
    AUTH_FAILED(401),

    /**
     * ★ <b>계좌 등록 자체가 없을 때만.</b>
     * 출금동의 없음/만료는 에러가 아니라 대화 응답이다.
     */
    CONSENT_REQUIRED(403),

    /** 리소스 없음 (예약 초안 없음 포함). */
    NOT_FOUND(404),

    /** 예약 확정 순간 슬롯이 만석. 서버가 초안을 다음 가용 슬롯으로 갱신해둔다. */
    SLOT_UNAVAILABLE(409),
    /** 완료된 action에 수정·재제출·도움 요청. 클라이언트는 무시하고 현재 상태를 재조회한다. */
    ACTION_ALREADY_COMPLETED(409),
    /** 예약이 이미 {@code cancelled}·{@code completed}. 슬롯 복원을 두 번 하지 않으려는 방어. */
    RESERVATION_ALREADY_CANCELLED(409),
    /** {@code POST /favorites} 별칭 중복. */
    FAVORITE_ALIAS_DUPLICATE(409),

    /** 그 외 서버 오류. */
    INTERNAL_ERROR(500),
    /** OpenAI·Typecast·SOLAPI 호출 실패. */
    UPSTREAM_ERROR(502),
    /** 위의 타임아웃. */
    UPSTREAM_TIMEOUT(504);

    private final int httpStatus;

    ErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    public int httpStatus() {
        return httpStatus;
    }
}
