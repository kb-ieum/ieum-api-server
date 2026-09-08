package com.kbieum.backend.finance.preference;

import com.kbieum.backend.contract.error.ApiException;
import com.kbieum.backend.contract.error.ErrorCode;
import com.kbieum.backend.contract.port.AccountAccessAuthPort;
import com.kbieum.backend.finance.adapter.TransferPort;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

@Service
@RequiredArgsConstructor
public class FavoriteService {
    private final FavoriteRecipientRepository repository;
    private final TransferPort transferPort;
    private final AccountAccessAuthPort authPort;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<FavoriteRecipient> findAll(String authorization, String deviceId) {
        return repository.findAllByUserIdOrderByCreatedAtAsc(authenticate(authorization, deviceId));
    }

    @Transactional
    public FavoriteRecipient create(String authorization, String deviceId, FavoriteRequest request) {
        String userId = authenticate(authorization, deviceId);
        if (request == null || blank(request.bankCode())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "bank_code가 필요합니다");
        }
        return create(userId, request);
    }

    @Transactional
    public FavoriteRecipient create(String userId, FavoriteRequest request) {
        validate(request);
        if (repository.existsByUserIdAndAlias(userId, request.alias().trim())) {
            throw new ApiException(ErrorCode.FAVORITE_ALIAS_DUPLICATE, "이미 사용 중인 별칭입니다");
        }
        TransferPort.ResolvedRecipient recipient = transferPort
                .resolveRecipient(request.bankCode(), request.accountNumber())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "계좌를 찾을 수 없습니다"));
        try {
            return repository.saveAndFlush(new FavoriteRecipient("fv_" + newId(), userId, request.alias().trim(),
                    recipient.accountNumber(), recipient.bankName(), recipient.holderName(), clock.instant()));
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(ErrorCode.FAVORITE_ALIAS_DUPLICATE, "이미 사용 중인 별칭입니다");
        }
    }

    @Transactional
    public void delete(String authorization, String deviceId, String favoriteId) {
        String userId = authenticate(authorization, deviceId);
        if (favoriteId == null || favoriteId.isBlank()) {
            throw new ApiException(ErrorCode.NOT_FOUND, "즐겨찾기를 찾을 수 없습니다");
        }
        FavoriteRecipient favorite = repository.findByFavoriteIdAndUserId(favoriteId, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "즐겨찾기를 찾을 수 없습니다"));
        repository.delete(favorite);
    }

    private String authenticate(String authorization, String deviceId) {
        return authPort.authenticate(bearerToken(authorization), deviceId);
    }

    private static void validate(FavoriteRequest request) {
        if (request == null || blank(request.alias()) || blank(request.accountNumber())
                || !request.accountNumber().matches("^[0-9]{11,14}$")) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "alias와 11~14자리 account_number가 필요합니다");
        }
    }

    private static String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).trim().isEmpty()) {
            throw new ApiException(ErrorCode.SESSION_EXPIRED, "Bearer Access Token이 필요합니다");
        }
        return authorization.substring(7).trim();
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static String newId() { return UUID.randomUUID().toString().replace("-", ""); }
}
