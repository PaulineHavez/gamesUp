package com.gamesup.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.gamesup.auth.dto.LoginRequest;
import com.gamesup.auth.refresh.RefreshTokenService;
import com.gamesup.security.jwt.JwtService;
import com.gamesup.user.User;
import com.gamesup.user.UserRepository;

/** Login, token refresh and logout logic. */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService,
            RefreshTokenService refreshTokenService, UserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userRepository = userRepository;
    }

    /**
     * Checks the email and password, then issues an access token and a refresh token.
     *
     * @throws BadCredentialsException if the email or the password is wrong
     */
    public AuthTokens login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));

        User user = userRepository.findByEmail(authentication.getName())
                // Throw a technical error: the email comes from a successful authentication
                .orElseThrow(() -> new IllegalStateException("No user matches the authenticated email"));
        return buildTokens(user, refreshTokenService.create(user));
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
        // Reload the user: the new access token carries their current email and role
        User user = userRepository.findById(rotation.userId())
                .orElseThrow(() -> new IllegalStateException("No user matches the refresh token"));
        return buildTokens(user, rotation.newRawToken());
    }

    /** Revokes the refresh token, if any: the client can no longer get new access tokens with it. */
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null) {
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    /** Issues the user's access token and groups both tokens with their lifetimes. */
    private AuthTokens buildTokens(User user, String refreshToken) {
        String accessToken = jwtService.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        return new AuthTokens(accessToken, jwtService.getAccessTokenExpiration(),
                refreshToken, refreshTokenService.getRefreshTokenExpiration());
    }
}
