package com.kbieum.backend.contract.port;

import java.util.Optional;

/**
 * {@code auth} 모듈(레인 C)이 구현한다. 사용자가 회원가입 때 등록한 집 좌표 조회.
 *
 * <p>FIN-07(통장 재발급, 완전대면 고정)처럼 {@code feasible='N'}이라 클라이언트에 내려보내지
 * 않고 서버가 곧바로 VISIT-02 초안을 만들어야 하는 action이 "어디서 가장 가까운 지점을
 * 찾을까"의 기준점으로 쓴다. R1 — {@code finance}·{@code visit} 등 다른 모듈이
 * {@code auth}의 {@code User}/{@code Address} 엔티티를 직접 조회하지 않는다.
 */
public interface HomeLocationPort {

    Optional<HomeLocation> findHome(String userId);

    record HomeLocation(double lat, double lng) {
    }
}
