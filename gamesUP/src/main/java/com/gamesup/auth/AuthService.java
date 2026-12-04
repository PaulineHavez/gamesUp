package com.gamesup.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.gamesup.auth.dto.LoginRequest;
import com.gamesup.auth.dto.TokenResponse;
import com.gamesup.security.jwt.JwtService;

/** Login logic: checks the credentials, then issues an access token. */
@Service
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * Checks the email and password, then issues an access token.
     *
     * @throws BadCredentialsException if the email or the password is wrong
     */
    public TokenResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));

        String accessToken = jwtService.generateAccessToken(authentication.getName());
        return new TokenResponse(accessToken, TOKEN_TYPE, jwtService.getAccessTokenExpiration().toSeconds());
    }
}
