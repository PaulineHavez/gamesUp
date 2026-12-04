package com.gamesup.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.gamesup.auth.dto.LoginRequest;
import com.gamesup.auth.refresh.RefreshTokenService;
import com.gamesup.security.jwt.JwtService;

/** Login, token refresh and logout logic. */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService,
            RefreshTokenService refreshTokenService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * Checks the email and password, then issues an access token and a refresh token.
     *
     * @throws BadCredentialsException if the email or the password is wrong
     */
    public AuthTokens login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));

        String email = authentication.getName();
        return buildTokens(jwtService.generateAccessToken(email), refreshTokenService.create(email));
    }

    /**
     * Exchanges a valid refresh token for a new access token and a new refresh token.
     *
     * @throws BadCredentialsException if the refresh token is missing, unknown, expired or already used
     */
    public AuthTokens refresh(String rawRefreshToken) {
        if (rawRefreshToken == null) {
            throw new BadCredentialsException("Missing refresh token");
        }
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
        return buildTokens(jwtService.generateAccessToken(rotation.email()), rotation.newRawToken());
    }

    /** Revokes the refresh token, if any: the client can no longer get new access tokens with it. */
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null) {
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    /** Groups both tokens with their lifetimes. */
    private AuthTokens buildTokens(String accessToken, String refreshToken) {
        return new AuthTokens(accessToken, jwtService.getAccessTokenExpiration(),
                refreshToken, refreshTokenService.getRefreshTokenExpiration());
    }
}
