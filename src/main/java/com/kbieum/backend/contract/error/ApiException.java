package com.kbieum.backend.contract.error;

/**
 * 모든 HTTP 에러 응답의 출처.
 *
 * <p>{@code common/}의 {@code @RestControllerAdvice}가 이 예외를 잡아
 * {@code { "error": { "code", "message", "detail" } }} 형태로 변환한다.
 *
 * <p>⚠️ <b>Spring Security의 기본 401도 같은 형태로 맞춰야 한다</b>
 * ({@code AuthenticationEntryPoint} 등록). 안 하면 인증 실패만 응답 모양이 달라져
 * 클라이언트가 두 형식을 다뤄야 한다.
 *
 * <p>⚠️ {@code message}는 <b>개발자용</b>이다. 사용자에게 그대로 보여주지 않는다.
 */
public class ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final ErrorCode code;
    /** nullable. 예: {@code FIELDS_INCOMPLETE}의 빈 키 목록. */
    private final transient Object detail;

    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public ApiException(ErrorCode code, String message, Object detail) {
        super(message);
        this.code = code;
        this.detail = detail;
    }

    public ErrorCode code() {
        return code;
    }

    public Object detail() {
        return detail;
    }
}
