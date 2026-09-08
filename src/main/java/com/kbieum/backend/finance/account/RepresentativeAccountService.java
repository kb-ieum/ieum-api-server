package com.kbieum.backend.finance.account;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.RepresentativeAccountPort;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RepresentativeAccountService {
    private final AccountRepository accounts;
    private final RepresentativeAccountPort representativeAccountPort;
    private final AccountAccessAuthPort authPort;
    private final Clock clock;

    @Transactional
    public Account change(String authorization, String deviceId, RepresentativeAccountRequest request) {
        return change(authenticate(authorization, deviceId), request == null ? null : request.accountId());
    }

    @Transactional
    public Account change(String userId, String accountId) {
        if (accountId == null || accountId.isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "account_id가 필요합니다");
        }
        Account selected = accounts.findByAccountIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "계좌를 찾을 수 없습니다"));
        accounts.findAllByUserIdOrderByCreatedAt(userId)
                .forEach(account -> account.changeRepresentative(
                        account.getAccountId().equals(selected.getAccountId()), clock.instant()));
        representativeAccountPort.setRepresentativeAccount(userId, selected.getAccountId());
        return selected;
    }

    private String authenticate(String authorization, String deviceId) {
        return authPort.authenticate(bearerToken(authorization), deviceId);
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return authorization.substring(7).trim();
    }
}
