package com.gamesup.security.jwt;

import java.time.Duration;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * JWT settings, bound from the "jwt.*" properties.
 *
 * @param issuer value of the "iss" claim, written in every token and checked on every request
 * @param publicKeyLocation PEM file of the RSA public key (X.509), used to check signatures
 * @param privateKeyLocation PEM file of the RSA private key (PKCS#8), used to sign tokens;
 *        never committed: given by the JWT_PRIVATE_KEY_LOCATION environment variable
 * @param accessTokenExpiration lifetime of an access token
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String issuer,
        Resource publicKeyLocation,
        Resource privateKeyLocation,
        Duration accessTokenExpiration) {

    public JwtProperties {
        // Fail at startup rather than at the first login if a property is missing
        Objects.requireNonNull(issuer, "jwt.issuer is required");
        Objects.requireNonNull(publicKeyLocation, "jwt.public-key-location is required");
        Objects.requireNonNull(privateKeyLocation, "jwt.private-key-location is required");
        Objects.requireNonNull(accessTokenExpiration, "jwt.access-token-expiration is required");
    }
}
