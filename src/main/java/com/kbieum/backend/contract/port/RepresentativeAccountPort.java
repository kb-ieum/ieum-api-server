package com.kbieum.backend.contract.port;

/** finance가 auth 소유 USER 엔티티를 직접 조회하지 않고 대표계좌를 연결하는 포트. */
public interface RepresentativeAccountPort {

    void setRepresentativeAccount(String userId, String accountId);
}
