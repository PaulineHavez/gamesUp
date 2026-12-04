package com.gamesup.auth;

import java.time.Duration;

/**
 * Tokens issued at login or refresh. The controller puts the access token in the body
 * and the refresh token in a cookie.
 *
 * @param accessToken signed JWT
 * @param accessTokenExpiration lifetime of the access token
 * @param refreshToken clear refresh token
 * @param refreshTokenExpiration lifetime of the refresh token
 */
public record AuthTokens(
        String accessToken,
        Duration accessTokenExpiration,
        String refreshToken,
        Duration refreshTokenExpiration) {
}
