package com.gamesup.user;

import static com.gamesup.IntegrationTestDataFactory.CLIENT_EMAIL;
import static com.gamesup.IntegrationTestDataFactory.USER_PASSWORD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;

/**
 * Integration tests for the user accounts: public sign-up, and the admin routes by id.
 * Real controller, service, security, password encoder and MySQL container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class UserIntegrationTest {

    private static final String USERS_URL = "/api/users";
    private static final String USER_URL = "/api/users/{id}";
    private static final String NEW_USER_EMAIL = "new.user@gamesup.com";
    private static final String NEW_USER_PASSWORD = "newPassword123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
    }

    /** Sends a sign-up request without token, with the given email. */
    private ResultActions performSignUp(String email) throws Exception {
        return mockMvc.perform(post(USERS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"lastName": "Martin", "firstName": "Alice", "email": "%s", "password": "%s"}
                        """.formatted(email, NEW_USER_PASSWORD)));
    }

    /** Sends a login request and returns its response. */
    private ResultActions performLogin(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    // ---------- create (sign-up) ----------

    @Test
    void create_shouldReturn201WithClientRoleAndNoPassword_whenEmailIsNew() throws Exception {
        // Act
        ResultActions response = performSignUp(NEW_USER_EMAIL);

        // Assert: the password is stored hashed with BCrypt, never in clear
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(NEW_USER_EMAIL))
                .andExpect(jsonPath("$.role").value("CLIENT"))
                // The password is excluded from UserResponse: it must never be returned, not even hashed
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();
        String userId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("http://localhost/api/users/" + userId);
        String storedPassword = userRepository.findById(userId).orElseThrow().getPassword();
        assertThat(storedPassword).isNotEqualTo(NEW_USER_PASSWORD);
        assertThat(passwordEncoder.matches(NEW_USER_PASSWORD, storedPassword)).isTrue();
    }

    @Test
    void create_shouldLetNewUserLogIn_whenSignUpSucceeds() throws Exception {
        // Arrange
        performSignUp(NEW_USER_EMAIL).andExpect(status().isCreated());

        // Act
        ResultActions response = performLogin(NEW_USER_EMAIL, NEW_USER_PASSWORD);

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void create_shouldIgnoreRole_whenSignUpSendsAdminRole() throws Exception {
        // Act: an unknown field of the request is ignored, so nobody can sign up as admin
        ResultActions response = mockMvc.perform(post(USERS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"lastName": "Martin", "firstName": "Alice", "email": "%s", "password": "%s", "role": "ADMIN"}
                        """.formatted(NEW_USER_EMAIL, NEW_USER_PASSWORD)));

        // Assert
        response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"));
    }

    @Test
    void create_shouldReturn409_whenEmailIsAlreadyUsed() throws Exception {
        // Arrange
        dataFactory.createClient();

        // Act
        ResultActions response = performSignUp(CLIENT_EMAIL);

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void create_shouldReturn400_whenEmailIsInvalid() throws Exception {
        // Act
        ResultActions response = performSignUp("not-an-email");

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    // ---------- getById / getAll ----------

    @Test
    void getById_shouldReturn200WithoutPassword_whenUserIsAdmin() throws Exception {
        // Arrange
        User client = dataFactory.createClient();

        // Act
        ResultActions response = mockMvc.perform(get(USER_URL, client.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CLIENT_EMAIL))
                // The password is excluded from UserResponse: it must never be returned, not even hashed
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void getById_shouldReturn403_whenClientReadsAnotherUser() throws Exception {
        // Arrange
        User client = dataFactory.createClient();
        User otherClient = dataFactory.createOtherClient();

        // Act
        ResultActions response = mockMvc.perform(get(USER_URL, otherClient.getId())
                .header(HttpHeaders.AUTHORIZATION, dataFactory.bearerTokenFor(client)));

        // Assert
        response.andExpect(status().isForbidden());
    }

    @Test
    void getById_shouldReturn404_whenUserDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(USER_URL, "unknown-user")
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void getAll_shouldReturn200WithUsers_whenUserIsAdmin() throws Exception {
        // Arrange
        User client = dataFactory.createClient();

        // Act
        ResultActions response = mockMvc.perform(get(USERS_URL).param("size", "50")
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(client.getId())));
    }

    // ---------- changeRole ----------

    @Test
    void changeRole_shouldGiveAdminRole_whenAdminPromotesClient() throws Exception {
        // Arrange
        User client = dataFactory.createClient();

        // Act
        ResultActions response = mockMvc.perform(put("/api/users/{id}/role", client.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "ADMIN"}
                        """));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
        assertThat(userRepository.findById(client.getId()).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void changeRole_shouldReturn403_whenClientTriesToPromoteThemself() throws Exception {
        // Arrange
        User client = dataFactory.createClient();

        // Act
        ResultActions response = mockMvc.perform(put("/api/users/{id}/role", client.getId())
                .header(HttpHeaders.AUTHORIZATION, dataFactory.bearerTokenFor(client))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "ADMIN"}
                        """));

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(userRepository.findById(client.getId()).orElseThrow().getRole()).isEqualTo(Role.CLIENT);
    }

    @Test
    void changeRole_shouldReturn400_whenRoleIsUnknown() throws Exception {
        // Arrange
        User client = dataFactory.createClient();

        // Act
        ResultActions response = mockMvc.perform(put("/api/users/{id}/role", client.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role": "SUPER_ADMIN"}
                        """));

        // Assert
        response.andExpect(status().isBadRequest());
    }

    // ---------- delete (anonymization) ----------

    @Test
    void delete_shouldAnonymizeUserAndBlockLogin_whenAdminDeletesUser() throws Exception {
        // Arrange
        User client = dataFactory.createClient();

        // Act
        ResultActions response = mockMvc.perform(delete(USER_URL, client.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert: the row is kept for the commands, but the personal data and the login are gone
        response.andExpect(status().isNoContent());
        User anonymizedUser = userRepository.findById(client.getId()).orElseThrow();
        assertThat(anonymizedUser.getEmail()).isNotEqualTo(CLIENT_EMAIL);
        assertThat(anonymizedUser.getLastName()).isEqualTo(User.ANONYMIZED_NAME);
        performLogin(CLIENT_EMAIL, USER_PASSWORD).andExpect(status().isUnauthorized());
    }
}
