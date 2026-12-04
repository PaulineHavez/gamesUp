package com.gamesup.security.jwt;

import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import com.gamesup.user.Role;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    private static final String ISSUER = "gamesup-test";
    private static final String SIGNED_TOKEN = "signed-token";
    private static final Duration ACCESS_TOKEN_EXPIRATION = Duration.ofMinutes(15);

    @Mock
    private JwtEncoder jwtEncoder;

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        // JwtProperties requires the key locations, but only JwtConfiguration reads them: empty placeholders are enough
        JwtProperties jwtProperties = new JwtProperties(ISSUER, new ByteArrayResource(new byte[0]),
                new ByteArrayResource(new byte[0]), ACCESS_TOKEN_EXPIRATION);
        jwtService = new JwtService(jwtEncoder, jwtProperties);
    }

    /** Stubs the encoder: the signature itself is done by Nimbus, not by JwtService. */
    private void stubEncoder() {
        when(jwtEncoder.encode(any())).thenReturn(Jwt.withTokenValue(SIGNED_TOKEN)
                .header("alg", "RS256")
                .subject(USER_ID)
                .build());
    }

    /** Returns the parameters given to the encoder by the last call. */
    private JwtEncoderParameters captureEncoderParameters() {
        ArgumentCaptor<JwtEncoderParameters> encoderParameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(encoderParameters.capture());
        return encoderParameters.getValue();
    }

    // ---------- generateAccessToken ----------

    @Test
    void generateAccessToken_shouldReturnSignedToken_whenUserIsGiven() {
        // Arrange
        stubEncoder();

        // Act
        String result = jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.CLIENT);

        // Assert
        assertThat(result).isEqualTo(SIGNED_TOKEN);
        assertThat(captureEncoderParameters().getJwsHeader().getAlgorithm()).isEqualTo(SignatureAlgorithm.RS256);
    }

    @Test
    void generateAccessToken_shouldPutUserIdEmailAndRoleInClaims_whenUserIsGiven() {
        // Arrange
        stubEncoder();

        // Act
        jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.ADMIN);

        // Assert
        JwtClaimsSet claims = captureEncoderParameters().getClaims();
        assertThat(claims.getSubject()).isEqualTo(USER_ID);
        assertThat(claims.getClaimAsString(JwtService.EMAIL_CLAIM)).isEqualTo(USER_EMAIL);
        assertThat(claims.getClaimAsStringList(JwtService.ROLES_CLAIM)).isEqualTo(List.of("ROLE_ADMIN"));
        assertThat(claims.getClaimAsString("iss")).isEqualTo(ISSUER);
    }

    @Test
    void generateAccessToken_shouldExpireAfterConfiguredLifetime_whenUserIsGiven() {
        // Arrange
        stubEncoder();

        // Act
        jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.CLIENT);

        // Assert
        JwtClaimsSet claims = captureEncoderParameters().getClaims();
        assertThat(Duration.between(claims.getIssuedAt(), claims.getExpiresAt())).isEqualTo(ACCESS_TOKEN_EXPIRATION);
    }

    @Test
    void generateAccessToken_shouldGiveEachTokenItsOwnId_whenCalledTwice() {
        // Arrange
        stubEncoder();

        // Act
        jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.CLIENT);
        jwtService.generateAccessToken(USER_ID, USER_EMAIL, Role.CLIENT);

        // Assert
        ArgumentCaptor<JwtEncoderParameters> encoderParameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder, times(2)).encode(encoderParameters.capture());
        List<JwtEncoderParameters> calls = encoderParameters.getAllValues();
        assertThat(calls.get(0).getClaims().getId()).isNotBlank()
                .isNotEqualTo(calls.get(1).getClaims().getId());
    }

    // ---------- getAccessTokenExpiration ----------

    @Test
    void getAccessTokenExpiration_shouldReturnConfiguredLifetime() {
        // Act
        Duration result = jwtService.getAccessTokenExpiration();

        // Assert
        assertThat(result).isEqualTo(ACCESS_TOKEN_EXPIRATION);
    }
}
