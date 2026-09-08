package com.kbieum.backend.finance.adapter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class MockAccountLinkAdapter implements AccountLinkPort {
    private static final LinkableAccount DEMO_ACCOUNT = new LinkableAccount(
            "ob_acc_1", "국민은행", "1234-**-****56", "입출금", new BigDecimal("320000"));

    @Override
    public List<LinkableAccount> findLinkableAccounts(String userId) {
        return List.of(DEMO_ACCOUNT);
    }

    @Override
    public Optional<LinkableAccount> findByExternalAccountId(String userId, String externalAccountId) {
        return DEMO_ACCOUNT.externalAccountId().equals(externalAccountId)
                ? Optional.of(DEMO_ACCOUNT) : Optional.empty();
    }
}
