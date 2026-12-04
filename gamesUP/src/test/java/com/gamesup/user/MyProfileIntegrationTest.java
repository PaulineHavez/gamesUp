package com.gamesup.user;

import static com.gamesup.common.AuthTestRequests.loginAndGetRefreshCookie;
import static com.gamesup.common.AuthTestRequests.performLogin;
import static com.gamesup.common.AuthTestRequests.performRefresh;
import static com.gamesup.common.IntegrationTestDataFactory.CLIENT_EMAIL;
import static com.gamesup.common.IntegrationTestDataFactory.OTHER_CLIENT_EMAIL;
import static com.gamesup.common.IntegrationTestDataFactory.USER_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.gamesup.common.IntegrationTest;
import com.gamesup.common.IntegrationTestDataFactory;
import com.gamesup.common.IntegrationTestTokens;

import jakarta.servlet.http.Cookie;

/**
 * Integration tests for /api/me: the signed-in user reads, changes and deletes their own account.
 * The user always comes from the token. Real controller, service, security and MySQL container.
 */
@IntegrationTest
class MyProfileIntegrationTest {

    private static final String ME_URL = "/api/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private IntegrationTestTokens tokens;

    @Autowired
    private UserRepository userRepository;

    private User client;
    private String clientToken;

    @BeforeEach
    void setUp() {
        client = dataFactory.createClient();
        clientToken = tokens.bearerTokenFor(client);
    }

    /** Sends a profile change of the client with the given JSON body. */
    private ResultActions performUpdate(String body) throws Exception {
        return mockMvc.perform(put(ME_URL)
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // ---------- get ----------

    @Test
    void get_shouldReturnProfileOfTokenUser_whenTokenIsValid() throws Exception {
        // Arrange: another user exists, only the token decides whose profile is returned
        dataFactory.createOtherClient();

        // Act
        ResultActions response = mockMvc.perform(get(ME_URL).header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(client.getId()))
                .andExpect(jsonPath("$.email").value(CLIENT_EMAIL))
                // The password is excluded from UserResponse: it must never be returned, not even hashed
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void get_shouldReturn401_whenTokenIsMissing() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(ME_URL));

        // Assert
        response.andExpect(status().isUnauthorized());
    }

    @Test
    void get_shouldReturn401_whenTokenIsForged() throws Exception {
        // Act: a token not signed with the server key is refused by the real JwtDecoder
        ResultActions response = mockMvc.perform(get(ME_URL)
                .header(HttpHeaders.AUTHORIZATION, "Bearer eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1c2VyIn0.forged"));

        // Assert
        response.andExpect(status().isUnauthorized());
    }

    // ---------- update ----------

    @Test
    void update_shouldChangeOnlySentFields_whenRequestIsValid() throws Exception {
        // Act
        ResultActions response = performUpdate("""
                {"phone": "0611111111"}
                """);

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("0611111111"))
                .andExpect(jsonPath("$.email").value(CLIENT_EMAIL));
    }

    @Test
    void update_shouldReturn409_whenNewEmailIsUsedByAnotherUser() throws Exception {
        // Arrange
        dataFactory.createOtherClient();

        // Act
        ResultActions response = performUpdate("""
                {"email": "%s"}
                """.formatted(OTHER_CLIENT_EMAIL));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(userRepository.findById(client.getId()).orElseThrow().getEmail()).isEqualTo(CLIENT_EMAIL);
    }

    @Test
    void update_shouldReturn400_whenNewPasswordIsTooShort() throws Exception {
        // Act
        ResultActions response = performUpdate("""
                {"password": "short"}
                """);

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void update_shouldEndSessionsAndAcceptNewPassword_whenPasswordChanges() throws Exception {
        // Arrange
        Cookie refreshCookie = loginAndGetRefreshCookie(mockMvc, CLIENT_EMAIL, USER_PASSWORD);

        // Act
        ResultActions response = performUpdate("""
                {"password": "newPassword123"}
                """);

        // Assert: the refresh token of the old session is revoked, only the new password works
        response.andExpect(status().isOk());
        performRefresh(mockMvc, refreshCookie).andExpect(status().isUnauthorized());
        performLogin(mockMvc, CLIENT_EMAIL, USER_PASSWORD).andExpect(status().isUnauthorized());
        performLogin(mockMvc, CLIENT_EMAIL, "newPassword123").andExpect(status().isOk());
    }

    // ---------- delete ----------

    @Test
    void delete_shouldAnonymizeTokenUserAndEndSessions() throws Exception {
        // Arrange
        Cookie refreshCookie = loginAndGetRefreshCookie(mockMvc, CLIENT_EMAIL, USER_PASSWORD);

        // Act
        ResultActions response = mockMvc.perform(delete(ME_URL).header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(userRepository.findById(client.getId()).orElseThrow().getLastName()).isEqualTo(User.ANONYMIZED_NAME);
        performRefresh(mockMvc, refreshCookie).andExpect(status().isUnauthorized());
        performLogin(mockMvc, CLIENT_EMAIL, USER_PASSWORD).andExpect(status().isUnauthorized());
    }
}
