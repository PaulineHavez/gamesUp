package com.gamesup.security.jwt;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.gamesup.user.Role;

/** Issues the signed access tokens. Their check is done by Spring Security (JwtDecoder). */
@Service
public class JwtService {

    /** Claim holding the user's authorities, e.g. ["ROLE_CLIENT"]. */
    public static final String ROLES_CLAIM = "roles";

    /** Claim holding the user's email, for display: the identity is the subject (user id). */
    public static final String EMAIL_CLAIM = "email";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;

    public JwtService(JwtEncoder jwtEncoder, JwtProperties jwtProperties) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = jwtProperties;
    }

    /**
     * Builds a signed access token: the subject is the user id, which never changes, unlike the email.
     * No sensitive data: the payload is readable.
     */
    public String generateAccessToken(String userId, String email, Role role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString()) // Add a unique "jti": lets a token be traced
                .issuer(jwtProperties.issuer())
                .issuedAt(now)
                .expiresAt(now.plus(jwtProperties.accessTokenExpiration()))
                .subject(userId)
                .claim(EMAIL_CLAIM, email)
                .claim(ROLES_CLAIM, List.of(role.toAuthority()))
                .build();

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /** Lifetime of an access token. */
    public Duration getAccessTokenExpiration() {
        return jwtProperties.accessTokenExpiration();
    }
}
