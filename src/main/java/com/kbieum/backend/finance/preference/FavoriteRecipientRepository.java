package com.kbieum.backend.finance.preference;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavoriteRecipientRepository extends JpaRepository<FavoriteRecipient, String> {
    Optional<FavoriteRecipient> findByUserIdAndAlias(String userId, String alias);
    Optional<FavoriteRecipient> findByFavoriteIdAndUserId(String favoriteId, String userId);
    List<FavoriteRecipient> findAllByUserIdOrderByCreatedAtAsc(String userId);
    boolean existsByUserIdAndAlias(String userId, String alias);
}
