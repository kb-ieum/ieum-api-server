package com.kbieum.backend.finance.adapter;

import com.kbieum.backend.contract.value.ProgressId;
import java.util.Optional;

/** 실제 오픈뱅킹 이용기관 연동 시 구현할 교체 경계. 해커톤에서는 빈 어댑터로만 둔다. */
public class OpenBankingTransferAdapter implements TransferPort {
    @Override
    public Optional<ResolvedRecipient> resolveRecipient(String bankCode, String accountNumber) {
        throw new UnsupportedOperationException("오픈뱅킹 계좌실명조회는 아직 연동되지 않았습니다");
    }

    @Override
    public TransferResult transfer(TransferCommand command) {
        throw new UnsupportedOperationException("오픈뱅킹 송금은 아직 연동되지 않았습니다");
    }

    @Override
    public TransferResult findResult(ProgressId idempotencyKey, String providerTransactionId) {
        throw new UnsupportedOperationException("오픈뱅킹 송금 결과 조회는 아직 연동되지 않았습니다");
    }
}
