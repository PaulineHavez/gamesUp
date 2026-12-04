package com.gamesup.user;

import static com.gamesup.IntegrationTestDataFactory.CLIENT_EMAIL;
import static com.gamesup.IntegrationTestDataFactory.OTHER_CLIENT_EMAIL;
import static com.gamesup.IntegrationTestDataFactory.USER_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;

import jakarta.servlet.http.Cookie;

/**
 * Integration tests for /api/me: the signed-in user reads, changes and deletes their own account.
 * The user always comes from the token. Real controller, service, security and MySQL container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class MyProfileIntegrationTest {

    private static final String ME_URL = "/api/me";
    private static final String COOKIE_NAME = "refresh_token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private UserRepository userRepository;

    private User client;
    private String clientToken;

    @BeforeEach
    void setUp() {
        client = dataFactory.createClient();
        clientToken = dataFactory.bearerTokenFor(client);
    }

    /** Sends a profile change of the client with the given JSON body. */
    private ResultActions performUpdate(String body) throws Exception {
        return mockMvc.perform(put(ME_URL)
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** Sends a login request and returns its response. */
    private ResultActions performLogin(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    /** Logs the client in and returns the refresh token cookie set by the server. */
    private Cookie loginAndGetRefreshCookie() throws Exception {
        return performLogin(CLIENT_EMAIL, USER_PASSWORD).andReturn().getResponse().getCookie(COOKIE_NAME);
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
        Cookie refreshCookie = loginAndGetRefreshCookie();

        // Act
        ResultActions response = performUpdate("""
                {"password": "newPassword123"}
                """);

        // Assert: the refresh token of the old session is revoked, only the new password works
        response.andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie)).andExpect(status().isUnauthorized());
        performLogin(CLIENT_EMAIL, USER_PASSWORD).andExpect(status().isUnauthorized());
        performLogin(CLIENT_EMAIL, "newPassword123").andExpect(status().isOk());
    }

    // ---------- delete ----------

    @Test
    void delete_shouldAnonymizeTokenUserAndEndSessions() throws Exception {
        // Arrange
        Cookie refreshCookie = loginAndGetRefreshCookie();

        // Act
        ResultActions response = mockMvc.perform(delete(ME_URL).header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(userRepository.findById(client.getId()).orElseThrow().getLastName()).isEqualTo(User.ANONYMIZED_NAME);
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie)).andExpect(status().isUnauthorized());
        performLogin(CLIENT_EMAIL, USER_PASSWORD).andExpect(status().isUnauthorized());
    }
}
