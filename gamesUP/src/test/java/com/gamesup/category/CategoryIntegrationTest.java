package com.gamesup.category;

import static com.gamesup.IntegrationTestDataFactory.CATEGORY_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;

/**
 * Integration tests for the categories: real controller, service, security and MySQL container.
 * The catalog is public for reading and reserved to admins for any change.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class CategoryIntegrationTest {

    private static final String CATEGORIES_URL = "/api/categories";
    private static final String CATEGORY_URL = "/api/categories/{id}";
    private static final String VALID_BODY = """
            {"name": "Party", "description": "Games for large groups"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private CategoryRepository categoryRepository;

    private String adminToken;
    private String clientToken;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
        clientToken = dataFactory.bearerTokenFor(dataFactory.createClient());
    }

    /** Sends a creation request with the given token (none if null) and JSON body. */
    private ResultActions performCreate(String token, String body) throws Exception {
        var request = post(CATEGORIES_URL).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, token);
        }
        return mockMvc.perform(request);
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201AndSaveCategory_whenAdminSendsValidCategory() throws Exception {
        // Act
        ResultActions response = performCreate(adminToken, VALID_BODY);

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Party"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn();
        String categoryId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/categories/" + categoryId);
        assertThat(categoryRepository.existsById(categoryId)).isTrue();
    }

    @Test
    void create_shouldReturn400WithInvalidFields_whenNameIsBlank() throws Exception {
        // Act
        ResultActions response = performCreate(adminToken, """
                {"name": "", "description": "Games for large groups"}
                """);

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void create_shouldReturn409_whenNameIsAlreadyUsed() throws Exception {
        // Arrange
        dataFactory.createCategory(CATEGORY_NAME);

        // Act
        ResultActions response = performCreate(adminToken, """
                {"name": "%s", "description": "Another description"}
                """.formatted(CATEGORY_NAME));

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void create_shouldReturn401_whenTokenIsMissing() throws Exception {
        // Act
        ResultActions response = performCreate(null, VALID_BODY);

        // Assert
        response.andExpect(status().isUnauthorized());
        assertThat(categoryRepository.existsByName("Party")).isFalse();
    }

    @Test
    void create_shouldReturn403_whenUserIsClient() throws Exception {
        // Act
        ResultActions response = performCreate(clientToken, VALID_BODY);

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(categoryRepository.existsByName("Party")).isFalse();
    }

    // ---------- getById / getAll ----------

    @Test
    void getById_shouldReturn200WithoutToken_whenCategoryExists() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();

        // Act
        ResultActions response = mockMvc.perform(get(CATEGORY_URL, category.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(category.getId()))
                .andExpect(jsonPath("$.name").value(CATEGORY_NAME));
    }

    @Test
    void getById_shouldReturn404ProblemDetail_whenCategoryDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(CATEGORY_URL, "unknown-category"));

        // Assert
        response.andExpect(status().isNotFound())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getAll_shouldReturn200WithPageWithoutToken() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();

        // Act
        ResultActions response = mockMvc.perform(get(CATEGORIES_URL).param("size", "50"));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(category.getId())));
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithNewName_whenAdminSendsValidChange() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();

        // Act
        ResultActions response = mockMvc.perform(put(CATEGORY_URL, category.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Deck building"}
                        """));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Deck building"))
                .andExpect(jsonPath("$.description").value(category.getDescription()));
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204AndRemoveCategory_whenCategoryHasNoGame() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();

        // Act
        ResultActions response = mockMvc.perform(delete(CATEGORY_URL, category.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(categoryRepository.existsById(category.getId())).isFalse();
    }

    @Test
    void delete_shouldReturn409_whenCategoryHasGames() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();
        dataFactory.createGame(category);

        // Act
        ResultActions response = mockMvc.perform(delete(CATEGORY_URL, category.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(categoryRepository.existsById(category.getId())).isTrue();
    }
}
