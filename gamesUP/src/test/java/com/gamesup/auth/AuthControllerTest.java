package com.gamesup.auth;

import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;

import com.gamesup.auth.dto.LoginRequest;
import com.gamesup.auth.dto.TokenResponse;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    private static final String ACCESS_TOKEN = "signed-access-token";
    private static final String REFRESH_TOKEN = "raw-refresh-token";
    private static final String NEW_REFRESH_TOKEN = "new-raw-refresh-token";
    private static final Duration ACCESS_TOKEN_EXPIRATION = Duration.ofMinutes(15);
    private static final Duration REFRESH_TOKEN_EXPIRATION = Duration.ofDays(7);

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    /** Builds the tokens returned by AuthService with the given refresh token. */
    private static AuthTokens createAuthTokens(String refreshToken) {
        return new AuthTokens(ACCESS_TOKEN, ACCESS_TOKEN_EXPIRATION, refreshToken, REFRESH_TOKEN_EXPIRATION);
    }

    /** Returns the Set-Cookie header of the response. */
    private static String getSetCookieHeader(ResponseEntity<?> response) {
        return response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
    }

    // ---------- login ----------

    @Test
    void login_shouldReturnAccessTokenInBody_whenCredentialsAreValid() {
        // Arrange
        LoginRequest request = new LoginRequest(USER_EMAIL, USER_PASSWORD);
        when(authService.login(request)).thenReturn(createAuthTokens(REFRESH_TOKEN));

        // Act
        ResponseEntity<TokenResponse> response = authController.login(request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(new TokenResponse(ACCESS_TOKEN, "Bearer", 900));
    }

    @Test
    void login_shouldSetSecureRefreshTokenCookie_whenCredentialsAreValid() {
        // Arrange
        LoginRequest request = new LoginRequest(USER_EMAIL, USER_PASSWORD);
        when(authService.login(request)).thenReturn(createAuthTokens(REFRESH_TOKEN));

        // Act
        ResponseEntity<TokenResponse> response = authController.login(request);

        // Assert
        assertThat(getSetCookieHeader(response))
                .startsWith("refresh_token=" + REFRESH_TOKEN + ";")
                .contains("Path=/api/auth", "Max-Age=604800", "Secure", "HttpOnly", "SameSite=Strict");
    }

    @Test
    void login_shouldThrowBadCredentials_whenPasswordIsWrong() {
        // Arrange
        LoginRequest request = new LoginRequest(USER_EMAIL, "wrongPassword");
        when(authService.login(request)).thenThrow(new BadCredentialsException("Bad credentials"));

        // Act & Assert
        assertThatThrownBy(() -> authController.login(request))
                .isInstanceOf(BadCredentialsException.class);
    }

    // ---------- refresh ----------

    @Test
    void refresh_shouldReturnNewAccessTokenAndCookie_whenCookieIsValid() {
        // Arrange
        when(authService.refresh(REFRESH_TOKEN)).thenReturn(createAuthTokens(NEW_REFRESH_TOKEN));

        // Act
        ResponseEntity<TokenResponse> response = authController.refresh(REFRESH_TOKEN);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(new TokenResponse(ACCESS_TOKEN, "Bearer", 900));
        assertThat(getSetCookieHeader(response)).startsWith("refresh_token=" + NEW_REFRESH_TOKEN + ";");
    }

    @Test
    void refresh_shouldThrowBadCredentials_whenCookieIsMissing() {
        // Arrange
        when(authService.refresh(null)).thenThrow(new BadCredentialsException("Missing refresh token"));

        // Act & Assert
        assertThatThrownBy(() -> authController.refresh(null))
                .isInstanceOf(BadCredentialsException.class);
    }

    // ---------- logout ----------

    @Test
    void logout_shouldRevokeTokenAndDeleteCookie_whenCookieIsSent() {
        // Act
        ResponseEntity<Void> response = authController.logout(REFRESH_TOKEN);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(getSetCookieHeader(response)).startsWith("refresh_token=;").contains("Path=/api/auth", "Max-Age=0");
        verify(authService).logout(REFRESH_TOKEN);
    }

    @Test
    void logout_shouldDeleteCookie_whenCookieIsMissing() {
        // Act
        ResponseEntity<Void> response = authController.logout(null);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(getSetCookieHeader(response)).contains("Max-Age=0");
        verify(authService).logout(null);
    }
}
