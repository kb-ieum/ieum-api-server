package com.kbieum.backend.finance.account;

import com.kbieum.backend.contract.port.AccountLinkedPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountLinkedAdapter implements AccountLinkedPort {
    private final AccountRepository accounts;

    @Override
    public boolean isLinked(String userId) {
        return accounts.existsByUserId(userId);
    }
}
