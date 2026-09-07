package com.kbieum.backend.contract.port;

/**
 * {@code auth} 모듈(레인 C)이 구현한다. 민감정보 게이트({@code FR-C-AUTH-06}, 5분) 확인.
 *
 * <p>{@code finance/inquiry}가 조회 진입 전에 부른다. 5분 초과면 리소스 경로는
 * {@code 401 REAUTH_REQUIRED}, 대화 경로는 {@code next{kind:"state", id:"REAUTH_REQUIRED"}}
 * <b>선제 신호</b>로 갈린다 — 대화 경로에서는 조회를 실행하지 않는다.
 *
 * <p>⚠️ <b>게이트를 막 통과했어도 송금은 {@code SELF_AUTH}를 다시 요구한다.</b>
 * 실행형은 게이트를 재사용하지 않는다.
 */
public interface AuthGatePort {

    /** {@code DEVICE.last_sensitive_auth_at}이 5분 이내면 true. */
    boolean isFresh(String userId, String deviceId);

    /** 인증 성공 시각 갱신. */
    void touch(String userId, String deviceId);
}
