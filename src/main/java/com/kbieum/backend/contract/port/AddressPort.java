package com.kbieum.backend.contract.port;

import java.util.Optional;

/**
 * {@code auth} 모듈이 구현한다. 일정 모듈이 ADDRESS 테이블을 직접 조회하지 않고
 * 저장된 장소의 표시 정보와 좌표를 얻을 때 사용한다.
 */
public interface AddressPort {

    Optional<AddressView> findById(String addressId);

    record AddressView(String addressId, String addressText, Double lat, Double lng) {
    }
}
