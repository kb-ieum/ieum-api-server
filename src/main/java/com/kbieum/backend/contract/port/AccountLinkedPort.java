package com.kbieum.backend.contract.port;

/** auth가 finance 저장소를 직접 참조하지 않고 사용자의 계좌 연동 여부를 조회하는 포트. */
public interface AccountLinkedPort {

    boolean isLinked(String userId);
}
