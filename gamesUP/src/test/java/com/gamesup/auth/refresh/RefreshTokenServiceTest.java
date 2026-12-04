package com.gamesup.auth.refresh;

import static com.gamesup.TestDataFactory.FIXED_DATE;
import static com.gamesup.TestDataFactory.USER_ID;
import static com.gamesup.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;

import com.gamesup.user.User;
import com.gamesup.user.UserCredentialsChangedEvent;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    private static final String RAW_TOKEN = "raw-refresh-token";
    private static final Duration EXPIRATION = Duration.ofDays(7);
    /** 32 random bytes in Base64 URL without padding. */
    private static final int RAW_TOKEN_LENGTH = 43;
    /** Fixed date far in the future: the token is valid whatever the day the tests run. */
    private static final LocalDateTime FAR_FUTURE = LocalDateTime.of(2999, 1, 1, 0, 0);

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService refreshTokenService;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(refreshTokenRepository, new RefreshTokenProperties(EXPIRATION));
    }

    /** Hashes a token like the service does: SHA-256 in hexadecimal. */
    private static String sha256Hex(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** Builds a stored token of the user, not revoked, expiring at the given date. */
    private static RefreshToken createStoredToken(User user, String rawToken, LocalDateTime expiresAt) {
        return new RefreshToken(sha256Hex(rawToken), user, expiresAt);
    }

    // ---------- getRefreshTokenExpiration ----------

    @Test
    void getRefreshTokenExpiration_shouldReturnConfiguredLifetime() {
        // Act
        Duration result = refreshTokenService.getRefreshTokenExpiration();

        // Assert
        assertThat(result).isEqualTo(EXPIRATION);
    }

    // ---------- create ----------

    @Test
    void create_shouldStoreOnlyHashOfToken_whenUserLogsIn() {
        // Arrange
        User user = createUser();

        // Act
        String rawToken = refreshTokenService.create(user);

        // Assert
        ArgumentCaptor<RefreshToken> savedToken = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(savedToken.capture());
        assertThat(rawToken).hasSize(RAW_TOKEN_LENGTH);
        assertThat(savedToken.getValue().getTokenHash()).isEqualTo(sha256Hex(rawToken)).isNotEqualTo(rawToken);
        assertThat(savedToken.getValue().getUser()).isSameAs(user);
        assertThat(savedToken.getValue().isRevoked()).isFalse();
    }

    @Test
    void create_shouldExpireAfterConfiguredLifetime_whenUserLogsIn() {
        // Arrange
        LocalDateTime before = LocalDateTime.now();

        // Act
        refreshTokenService.create(createUser());

        // Assert
        LocalDateTime after = LocalDateTime.now();
        ArgumentCaptor<RefreshToken> savedToken = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(savedToken.capture());
        assertThat(savedToken.getValue().getExpiresAt())
                .isBetween(before.plus(EXPIRATION), after.plus(EXPIRATION));
    }

    @Test
    void create_shouldReturnDifferentTokens_whenCalledTwice() {
        // Arrange
        User user = createUser();

        // Act
        String firstToken = refreshTokenService.create(user);
        String secondToken = refreshTokenService.create(user);

        // Assert
        assertThat(firstToken).isNotEqualTo(secondToken);
    }

    // ---------- rotate ----------

    @Test
    void rotate_shouldRevokeCurrentTokenAndCreateNewOne_whenTokenIsValid() {
        // Arrange
        RefreshToken currentToken = createStoredToken(createUser(), RAW_TOKEN, FAR_FUTURE);
        when(refreshTokenRepository.findByTokenHash(sha256Hex(RAW_TOKEN))).thenReturn(Optional.of(currentToken));

        // Act
        RefreshTokenService.Rotation result = refreshTokenService.rotate(RAW_TOKEN);

        // Assert
        assertThat(currentToken.isRevoked()).isTrue();
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.newRawToken()).hasSize(RAW_TOKEN_LENGTH).isNotEqualTo(RAW_TOKEN);
        ArgumentCaptor<RefreshToken> newToken = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(newToken.capture());
        assertThat(newToken.getValue().getTokenHash()).isEqualTo(sha256Hex(result.newRawToken()));
    }

    @Test
    void rotate_shouldThrowBadCredentials_whenTokenIsUnknown() {
        // Arrange
        when(refreshTokenRepository.findByTokenHash(sha256Hex(RAW_TOKEN))).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> refreshTokenService.rotate(RAW_TOKEN))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid refresh token");
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void rotate_shouldRevokeAllUserTokens_whenUsedTokenIsSentAgain() {
        // Arrange: the token was already rotated, so the user holds a newer active token
        User user = createUser();
        RefreshToken usedToken = createStoredToken(user, RAW_TOKEN, FAR_FUTURE);
        usedToken.revoke();
        RefreshToken newerToken = createStoredToken(user, "newer-raw-token", FAR_FUTURE);
        when(refreshTokenRepository.findByTokenHash(sha256Hex(RAW_TOKEN))).thenReturn(Optional.of(usedToken));
        when(refreshTokenRepository.findAllByUserIdAndRevokedFalse(USER_ID)).thenReturn(List.of(newerToken));

        // Act & Assert
        assertThatThrownBy(() -> refreshTokenService.rotate(RAW_TOKEN))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(newerToken.isRevoked()).isTrue();
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void rotate_shouldThrowBadCredentials_whenTokenIsExpired() {
        // Arrange
        RefreshToken expiredToken = createStoredToken(createUser(), RAW_TOKEN, FIXED_DATE);
        when(refreshTokenRepository.findByTokenHash(sha256Hex(RAW_TOKEN))).thenReturn(Optional.of(expiredToken));

        // Act & Assert
        assertThatThrownBy(() -> refreshTokenService.rotate(RAW_TOKEN))
                .isInstanceOf(BadCredentialsException.class);
        verify(refreshTokenRepository, never()).save(any());
        // An expired token is not a sign of theft: the user's other tokens stay valid
        verify(refreshTokenRepository, never()).findAllByUserIdAndRevokedFalse(anyString());
    }

    // ---------- revoke ----------

    @Test
    void revoke_shouldRevokeToken_whenTokenExists() {
        // Arrange
        RefreshToken storedToken = createStoredToken(createUser(), RAW_TOKEN, FAR_FUTURE);
        when(refreshTokenRepository.findByTokenHash(sha256Hex(RAW_TOKEN))).thenReturn(Optional.of(storedToken));

        // Act
        refreshTokenService.revoke(RAW_TOKEN);

        // Assert
        assertThat(storedToken.isRevoked()).isTrue();
    }

    @Test
    void revoke_shouldDoNothing_whenTokenIsUnknown() {
        // Arrange
        when(refreshTokenRepository.findByTokenHash(sha256Hex(RAW_TOKEN))).thenReturn(Optional.empty());

        // Act & Assert
        assertThatCode(() -> refreshTokenService.revoke(RAW_TOKEN)).doesNotThrowAnyException();
    }

    // ---------- revokeAllOnCredentialsChange ----------

    @Test
    void revokeAllOnCredentialsChange_shouldRevokeEveryActiveToken_whenCredentialsChange() {
        // Arrange: the user is logged in on two devices
        User user = createUser();
        RefreshToken firstToken = createStoredToken(user, "first-raw-token", FAR_FUTURE);
        RefreshToken secondToken = createStoredToken(user, "second-raw-token", FAR_FUTURE);
        when(refreshTokenRepository.findAllByUserIdAndRevokedFalse(USER_ID))
                .thenReturn(List.of(firstToken, secondToken));

        // Act
        refreshTokenService.revokeAllOnCredentialsChange(new UserCredentialsChangedEvent(USER_ID));

        // Assert
        assertThat(firstToken.isRevoked()).isTrue();
        assertThat(secondToken.isRevoked()).isTrue();
    }
}
