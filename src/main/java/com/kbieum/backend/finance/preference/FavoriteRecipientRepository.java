package com.kbieum.backend.finance.preference;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavoriteRecipientRepository extends JpaRepository<FavoriteRecipient, String> {
    Optional<FavoriteRecipient> findByUserIdAndAlias(String userId, String alias);
}
