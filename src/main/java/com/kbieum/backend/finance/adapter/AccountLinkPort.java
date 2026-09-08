package com.kbieum.backend.finance.adapter;

import java.util.List;
import java.util.Optional;

public interface AccountLinkPort {
    List<LinkableAccount> findLinkableAccounts(String userId);
    Optional<LinkableAccount> findByExternalAccountId(String userId, String externalAccountId);
}
