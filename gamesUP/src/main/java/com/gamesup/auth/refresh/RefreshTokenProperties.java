package com.gamesup.auth.refresh;

import java.time.Duration;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Refresh token settings, bound from the "refresh-token.*" properties.
 *
 * @param expiration lifetime of a refresh token
 */
@ConfigurationProperties(prefix = "refresh-token")
public record RefreshTokenProperties(Duration expiration) {

    public RefreshTokenProperties {
        // Fail at startup rather than at the first login if the property is missing
        Objects.requireNonNull(expiration, "refresh-token.expiration is required");
    }
}
