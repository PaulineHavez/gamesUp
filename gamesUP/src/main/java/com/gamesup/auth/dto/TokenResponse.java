package com.gamesup.auth.dto;

/**
 * @param accessToken signed JWT
 * @param tokenType always "Bearer"
 * @param expiresIn lifetime of the access token, in seconds
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
