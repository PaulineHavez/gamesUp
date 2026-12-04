package com.gamesup.auth.refresh;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.user.User;
import com.gamesup.user.UserCredentialsChangedEvent;
import com.gamesup.user.UserRepository;

/** Creates, rotates and revokes the refresh tokens. */
@Service
@EnableConfigurationProperties(RefreshTokenProperties.class)
public class RefreshTokenService {

    private static final int TOKEN_SIZE_IN_BYTES = 32;
    private static final String INVALID_REFRESH_TOKEN = "Invalid refresh token";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final RefreshTokenProperties refreshTokenProperties;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, UserRepository userRepository,
            RefreshTokenProperties refreshTokenProperties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.refreshTokenProperties = refreshTokenProperties;
    }

    /** Result of a rotation: the email of the token owner and the new clear token. */
    public record Rotation(String email, String newRawToken) {
    }

    /** Lifetime of a refresh token. */
    public Duration getRefreshTokenExpiration() {
        return refreshTokenProperties.expiration();
    }

    /** Creates a refresh token for the user and returns its clear value (256 random bits, Base64 URL). */
    @Transactional
    public String create(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("No user matches the authenticated email"));
        return createFor(user);
    }

    /**
     * Exchanges a valid refresh token for a new one; the old one can no longer be used.
     *
     * @throws BadCredentialsException if the token is unknown, expired or already used
     */
    // Keep the revocation on reuse: it must be committed even though an exception is thrown
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public Rotation rotate(String rawToken) {
        RefreshToken currentToken = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new BadCredentialsException(INVALID_REFRESH_TOKEN));
        User user = currentToken.getUser();

        if (currentToken.isRevoked()) {
            // Revoke all the user's tokens: a used token sent again means it was probably stolen
            revokeAllForUser(user.getId());
            throw new BadCredentialsException(INVALID_REFRESH_TOKEN);
        }
        if (currentToken.isExpiredAt(LocalDateTime.now())) {
            throw new BadCredentialsException(INVALID_REFRESH_TOKEN);
        }

        currentToken.revoke();
        return new Rotation(user.getEmail(), createFor(user));
    }

    /** Revokes the given refresh token, if it exists. */
    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(RefreshToken::revoke);
    }

    /** Revokes all the user's refresh tokens when their credentials change (used by Spring events). */
    @EventListener
    @Transactional
    public void revokeAllOnCredentialsChange(UserCredentialsChangedEvent event) {
        revokeAllForUser(event.userId());
    }

    /** Revokes every active refresh token of the user. */
    private void revokeAllForUser(String userId) {
        refreshTokenRepository.findAllByUserIdAndRevokedFalse(userId).forEach(RefreshToken::revoke);
    }

    /** Saves the hash of a new random token for the user and returns the clear token. */
    private String createFor(User user) {
        byte[] randomBytes = new byte[TOKEN_SIZE_IN_BYTES];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        LocalDateTime expiresAt = LocalDateTime.now().plus(refreshTokenProperties.expiration());
        refreshTokenRepository.save(new RefreshToken(hash(rawToken), user, expiresAt));
        return rawToken;
    }

    /** Hashes the token with SHA-256, in hexadecimal (64 characters). */
    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
