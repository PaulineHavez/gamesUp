package com.gamesup.auth;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gamesup.auth.dto.LoginRequest;
import com.gamesup.auth.dto.TokenResponse;

import jakarta.validation.Valid;

/**
 * HTTP layer of the authentication: the access token goes in the JSON body,
 * the refresh token in an HttpOnly cookie.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final String REFRESH_TOKEN_COOKIE = "refresh_token";

    private static final String TOKEN_TYPE = "Bearer";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Returns an access token to send as "Authorization: Bearer <token>", and sets the refresh token cookie. */
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return buildTokenResponse(authService.login(request));
    }

    /** Exchanges the refresh token cookie for a new access token and a new refresh token cookie. */
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        return buildTokenResponse(authService.refresh(refreshToken));
    }

    /** Revokes the refresh token and deletes its cookie. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_TOKEN_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);
        // Delete the cookie: same name and path with a max age of 0
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, buildRefreshTokenCookie("", Duration.ZERO).toString())
                .build();
    }

    /** Builds the 200 response: access token in the body, refresh token in the cookie. */
    private ResponseEntity<TokenResponse> buildTokenResponse(AuthTokens tokens) {
        TokenResponse body = new TokenResponse(tokens.accessToken(), TOKEN_TYPE,
                tokens.accessTokenExpiration().toSeconds());
        ResponseCookie refreshTokenCookie = buildRefreshTokenCookie(tokens.refreshToken(),
                tokens.refreshTokenExpiration());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.toString())
                .body(body);
    }

    /** Builds the refresh token cookie, hidden from JavaScript and sent only to /api/auth. */
    private static ResponseCookie buildRefreshTokenCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_TOKEN_COOKIE, value)
                .httpOnly(true)     // Hide from JavaScript: an XSS cannot steal it
                .secure(true)       // Send over HTTPS only (browsers accept it on http://localhost)
                .sameSite("Strict") // Never send from another site: protects from CSRF
                .path("/api/auth")  // Send only to /refresh and /logout
                .maxAge(maxAge)
                .build();
    }
}
