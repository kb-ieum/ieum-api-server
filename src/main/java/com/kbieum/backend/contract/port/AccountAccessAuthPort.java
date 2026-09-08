package com.kbieum.backend.contract.port;

/** 금융 계좌 API가 인증 모듈의 구현을 직접 참조하지 않고 요청과 계좌 연동 ticket을 검증한다. */
public interface AccountAccessAuthPort {

    /** Access Token과 기기를 검증하고 인증된 사용자 ID를 반환한다. */
    String authenticate(String accessToken, String deviceId);

    /** account_link 목적의 SMS ticket이 인증된 사용자의 전화번호로 발급됐는지 확인하고 소비한다. */
    void verifyAccountLinkTicket(String ticket, String authenticatedUserId);
}
