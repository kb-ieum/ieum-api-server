package com.kbieum.backend.finance.preference;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;

public record FavoriteResponse(
        @JsonProperty("favorite_id") String favoriteId,
        String alias,
        @JsonProperty("bank_name") String bankName,
        @JsonProperty("account_number_masked") String accountNumberMasked,
        @JsonProperty("holder_name") String holderName,
        @JsonProperty("created_at") Instant createdAt
) {
    public static FavoriteResponse from(FavoriteRecipient favorite) {
        return new FavoriteResponse(favorite.getFavoriteId(), favorite.getAlias(), favorite.getBankName(),
                mask(favorite.getAccountNumber()), favorite.getHolderName(), favorite.getCreatedAt());
    }

    private static String mask(String accountNumber) {
        return accountNumber.substring(0, 4) + "-**-****" + accountNumber.substring(accountNumber.length() - 2);
    }

    public record ListResponse(List<FavoriteResponse> favorites) {
        public static ListResponse from(List<FavoriteRecipient> favorites) {
            return new ListResponse(favorites.stream().map(FavoriteResponse::from).toList());
        }
    }
}
