package com.gamesup.auth;

import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.USER_PASSWORD;
import static com.gamesup.common.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import com.gamesup.auth.dto.LoginRequest;
import com.gamesup.auth.refresh.RefreshTokenService;
import com.gamesup.security.jwt.JwtService;
import com.gamesup.user.Role;
import com.gamesup.user.User;
import com.gamesup.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String ACCESS_TOKEN = "signed-access-token";
    private static final String REFRESH_TOKEN = "raw-refresh-token";
    private static final String NEW_REFRESH_TOKEN = "new-raw-refresh-token";
    private static final Duration ACCESS_TOKEN_EXPIRATION = Duration.ofMinutes(15);
    private static final Duration REFRESH_TOKEN_EXPIRATION = Duration.ofDays(7);

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AuthService authService;

    /** Builds what the AuthenticationManager returns after a successful login. */
    private static Authentication createAuthenticatedUser() {
        return UsernamePasswordAuthenticationToken.authenticated(USER_EMAIL, null,
                List.of(new SimpleGrantedAuthority("ROLE_CLIENT")));
    }

    /** Stubs the lifetimes that AuthService copies into AuthTokens. */
    private void stubTokenLifetimes() {
        when(jwtService.getAccessTokenExpiration()).thenReturn(ACCESS_TOKEN_EXPIRATION);
        when(refreshTokenService.getRefreshTokenExpiration()).thenReturn(REFRESH_TOKEN_EXPIRATION);
    }

    // ---------- login ----------

    @Test
    void login_shouldReturnBothTokens_whenCredentialsAreValid() {
        // Arrange
        User user = createUser();
        when(authenticationManager.authenticate(any())).thenReturn(createAuthenticatedUser());
        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(user));
        when(refreshTokenService.create(user)).thenReturn(REFRESH_TOKEN);
        when(jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.CLIENT)).thenReturn(ACCESS_TOKEN);
        stubTokenLifetimes();

        // Act
        AuthTokens result = authService.login(new LoginRequest(USER_EMAIL, USER_PASSWORD));

        // Assert
        assertThat(result).isEqualTo(new AuthTokens(ACCESS_TOKEN, ACCESS_TOKEN_EXPIRATION,
                REFRESH_TOKEN, REFRESH_TOKEN_EXPIRATION));
    }

    @Test
    void login_shouldCheckEmailAndPasswordOfRequest_whenUserLogsIn() {
        // Arrange
        User user = createUser();
        when(authenticationManager.authenticate(any())).thenReturn(createAuthenticatedUser());
        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(user));
        when(refreshTokenService.create(user)).thenReturn(REFRESH_TOKEN);
        when(jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.CLIENT)).thenReturn(ACCESS_TOKEN);
        stubTokenLifetimes();

        // Act
        authService.login(new LoginRequest(USER_EMAIL, USER_PASSWORD));

        // Assert
        ArgumentCaptor<Authentication> checkedCredentials = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(checkedCredentials.capture());
        assertThat(checkedCredentials.getValue().getPrincipal()).isEqualTo(USER_EMAIL);
        assertThat(checkedCredentials.getValue().getCredentials()).isEqualTo(USER_PASSWORD);
        assertThat(checkedCredentials.getValue().isAuthenticated()).isFalse();
    }

    @Test
    void login_shouldThrowBadCredentials_whenPasswordIsWrong() {
        // Arrange
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        // Act & Assert
        assertThatThrownBy(() -> authService.login(new LoginRequest(USER_EMAIL, "wrongPassword")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(userRepository, jwtService, refreshTokenService);
    }

    // ---------- refresh ----------

    @Test
    void refresh_shouldIssueTokensWithCurrentRole_whenRefreshTokenIsValid() {
        // Arrange: the user was promoted after their login
        User user = createUser();
        user.setRole(Role.ADMIN);
        when(refreshTokenService.rotate(REFRESH_TOKEN))
                .thenReturn(new RefreshTokenService.Rotation(USER_ID, NEW_REFRESH_TOKEN));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.ADMIN)).thenReturn(ACCESS_TOKEN);
        stubTokenLifetimes();

        // Act
        AuthTokens result = authService.refresh(REFRESH_TOKEN);

        // Assert: the new access token carries the current role, not the one from the login
        assertThat(result).isEqualTo(new AuthTokens(ACCESS_TOKEN, ACCESS_TOKEN_EXPIRATION,
                NEW_REFRESH_TOKEN, REFRESH_TOKEN_EXPIRATION));
        verify(jwtService).generateAccessToken(USER_ID, USER_EMAIL, Role.ADMIN);
    }

    @Test
    void refresh_shouldThrowBadCredentials_whenRefreshTokenIsMissing() {
        // Act & Assert
        assertThatThrownBy(() -> authService.refresh(null))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Missing refresh token");
        verifyNoInteractions(refreshTokenService, userRepository, jwtService);
    }

    @Test
    void refresh_shouldThrowBadCredentials_whenRefreshTokenIsInvalid() {
        // Arrange
        when(refreshTokenService.rotate(REFRESH_TOKEN)).thenThrow(new BadCredentialsException("Invalid refresh token"));

        // Act & Assert
        assertThatThrownBy(() -> authService.refresh(REFRESH_TOKEN))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(userRepository, jwtService);
    }

    // ---------- logout ----------

    @Test
    void logout_shouldRevokeRefreshToken_whenCookieIsSent() {
        // Act
        authService.logout(REFRESH_TOKEN);

        // Assert
        verify(refreshTokenService).revoke(REFRESH_TOKEN);
    }

    @Test
    void logout_shouldDoNothing_whenCookieIsMissing() {
        // Act
        authService.logout(null);

        // Assert
        verifyNoInteractions(refreshTokenService);
    }
}
