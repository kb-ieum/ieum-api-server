package com.kbieum.backend.finance.account;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.contract.port.RepresentativeAccountPort;
import com.kbieum.backend.finance.adapter.AccountLinkPort;
import com.kbieum.backend.finance.adapter.LinkableAccount;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountLinkService {
    private final AccountRepository accountRepository;
    private final AccountConsentRepository consentRepository;
    private final AccountLinkPort accountLinkPort;
    private final AccountAccessAuthPort authPort;
    private final RepresentativeAccountPort representativeAccountPort;
    private final Clock clock;

    public List<LinkableAccount> findLinkable(String authorization, String deviceId) {
        String userId = authenticate(authorization, deviceId);
        return accountLinkPort.findLinkableAccounts(userId);
    }

    @Transactional
    public AccountLinkResult link(String authorization, String deviceId, AccountLinkRequest request) {
        String userId = authenticate(authorization, deviceId);
        validateLinkRequest(request);
        authPort.verifyAccountLinkTicket(request.ticket(), userId);
        Instant now = clock.instant();

        AccountConsent inquiry = activateConsent(userId, ConsentType.inquiry, now, null);
        AccountConsent transfer = request.consents().transfer()
                ? activateConsent(userId, ConsentType.transfer, now, transferExpiry(now)) : null;

        boolean firstAccount = !accountRepository.existsByUserId(userId);
        List<Account> linked = new ArrayList<>();
        for (String externalId : new LinkedHashSet<>(request.externalAccountIds())) {
            LinkableAccount external = accountLinkPort.findByExternalAccountId(userId, externalId)
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "연동 가능한 계좌를 찾을 수 없습니다"));
            Account account = accountRepository
                    .findByUserIdAndAccountNumberMasked(userId, external.accountNumberMasked())
                    .orElseGet(() -> accountRepository.save(new Account(
                            newId("ac_"), userId, inquiry.getConsentId(), external.bankName(),
                            external.accountNumberMasked(), external.accountType(), external.balance(),
                            firstAccount && linked.isEmpty(), now, now)));
            linked.add(account);
        }
        if (firstAccount && !linked.isEmpty()) {
            representativeAccountPort.setRepresentativeAccount(userId, linked.getFirst().getAccountId());
        }
        List<AccountConsent> consents = transfer == null ? List.of(inquiry) : List.of(inquiry, transfer);
        return new AccountLinkResult(linked, consents);
    }

    public List<AccountConsent> findConsents(String authorization, String deviceId) {
        String userId = authenticate(authorization, deviceId);
        return consentRepository.findAllByUserIdOrderByConsentType(userId);
    }

    @Transactional
    public AccountConsent renewTransferConsent(String authorization, String deviceId,
                                               TransferConsentRequest request) {
        String userId = authenticate(authorization, deviceId);
        if (request == null || request.ticket() == null || request.ticket().isBlank()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "ticket이 필요합니다");
        }
        authPort.verifyAccountLinkTicket(request.ticket(), userId);
        Instant now = clock.instant();
        return activateConsent(userId, ConsentType.transfer, now, transferExpiry(now));
    }

    private AccountConsent activateConsent(String userId, ConsentType type, Instant now, Instant expiresAt) {
        AccountConsent consent = consentRepository
                .findFirstByUserIdAndConsentTypeOrderByConsentedAtDesc(userId, type)
                .orElseGet(() -> new AccountConsent(newId("co_"), userId, type, now, expiresAt,
                        ConsentStatus.active));
        consent.activate(now, expiresAt);
        return consentRepository.save(consent);
    }

    private String authenticate(String authorization, String deviceId) {
        return authPort.authenticate(bearerToken(authorization), deviceId);
    }

    private static void validateLinkRequest(AccountLinkRequest request) {
        if (request == null || request.ticket() == null || request.ticket().isBlank()
                || request.externalAccountIds() == null || request.externalAccountIds().isEmpty()
                || request.externalAccountIds().stream().anyMatch(id -> id == null || id.isBlank())
                || request.consents() == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "ticket·external_account_ids·consents가 모두 필요합니다");
        }
        if (!request.consents().inquiry()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "계좌 등록에는 조회 동의가 필요합니다");
        }
    }

    private static String bearerToken(String value) {
        if (value == null || !value.startsWith("Bearer ") || value.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return value.substring(7).trim();
    }

    private static Instant transferExpiry(Instant now) {
        return now.atZone(ZoneOffset.UTC).plusYears(1).toInstant();
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().replace("-", "");
    }

    public record AccountLinkResult(List<Account> accounts, List<AccountConsent> consents) {
    }
}
