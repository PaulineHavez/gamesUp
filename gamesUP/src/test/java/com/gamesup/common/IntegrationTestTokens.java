package com.gamesup.common;

import org.springframework.stereotype.Component;

import com.gamesup.security.jwt.JwtService;
import com.gamesup.user.User;

/**
 * Signs real access tokens for the integration tests, with the test key pair.
 * <p>
 * Found by the component scan of the application (it is under com.gamesup), like IntegrationTestDataFactory.
 */
@Component
public class IntegrationTestTokens {

    private final JwtService jwtService;

    public IntegrationTestTokens(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    /** Returns the Authorization header value of the user: a real token signed with the test key. */
    public String bearerTokenFor(User user) {
        return "Bearer " + jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
    }
}
