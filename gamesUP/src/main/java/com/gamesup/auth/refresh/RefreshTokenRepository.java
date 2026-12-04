package com.gamesup.auth.refresh;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {

    /** Finds the token and locks its row until the transaction ends (SELECT ... FOR UPDATE). */
    // Lock the row: two simultaneous refreshes with the same token must not both see it as unused
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Lists the user's tokens that are not revoked yet. */
    List<RefreshToken> findAllByUserIdAndRevokedFalse(String userId);
}
