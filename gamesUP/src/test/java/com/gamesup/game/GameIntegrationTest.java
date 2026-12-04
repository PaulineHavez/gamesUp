package com.gamesup.game;

import static com.gamesup.IntegrationTestDataFactory.CATEGORY_NAME;
import static com.gamesup.IntegrationTestDataFactory.GAME_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;
import com.gamesup.category.Category;
import com.gamesup.user.User;
import com.jayway.jsonpath.JsonPath;

/** Integration tests for the games: real controller, service, security and MySQL container. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class GameIntegrationTest {

    private static final String GAMES_URL = "/api/games";
    private static final String GAME_URL = "/api/games/{id}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private GameRepository gameRepository;

    private String adminToken;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
    }

    /** Sends a creation request as admin with the given JSON body. */
    private ResultActions performCreateAsAdmin(String body) throws Exception {
        return mockMvc.perform(post(GAMES_URL)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithCategoryName_whenCategoryExists() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();

        // Act
        ResultActions response = performCreateAsAdmin("""
                {"name": "Azul", "categoryId": "%s"}
                """.formatted(category.getId()));

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Azul"))
                .andExpect(jsonPath("$.categoryId").value(category.getId()))
                .andExpect(jsonPath("$.categoryName").value(CATEGORY_NAME))
                .andReturn();
        String gameId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("http://localhost/api/games/" + gameId);
        assertThat(gameRepository.existsById(gameId)).isTrue();
    }

    @Test
    void create_shouldReturn404_whenCategoryDoesNotExist() throws Exception {
        // Act
        ResultActions response = performCreateAsAdmin("""
                {"name": "Azul", "categoryId": "unknown-category"}
                """);

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void create_shouldReturn400_whenCategoryIdIsMissing() throws Exception {
        // Act
        ResultActions response = performCreateAsAdmin("""
                {"name": "Azul"}
                """);

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.categoryId").exists());
    }

    @Test
    void create_shouldReturn403_whenUserIsClient() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();
        String clientToken = dataFactory.bearerTokenFor(dataFactory.createClient());
        long gameCountBefore = gameRepository.count();

        // Act
        ResultActions response = mockMvc.perform(post(GAMES_URL)
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Azul", "categoryId": "%s"}
                        """.formatted(category.getId())));

        // Assert: the request is stopped by security, no game is saved
        response.andExpect(status().isForbidden());
        assertThat(gameRepository.count()).isEqualTo(gameCountBefore);
    }

    // ---------- getById / getByCategory ----------

    @Test
    void getById_shouldReturn200WithoutToken_whenGameExists() throws Exception {
        // Arrange
        Game game = dataFactory.createGame();

        // Act
        ResultActions response = mockMvc.perform(get(GAME_URL, game.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(GAME_NAME));
    }

    @Test
    void getById_shouldReturn404_whenGameDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(GAME_URL, "unknown-game"));

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void getByCategory_shouldReturnOnlyGamesOfCategory() throws Exception {
        // Arrange
        Category category = dataFactory.createCategory();
        Game game = dataFactory.createGame(category);
        dataFactory.createGame(dataFactory.createCategory("Party"));

        // Act
        ResultActions response = mockMvc.perform(get("/api/categories/{categoryId}/games", category.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(game.getId())));
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithNewCategory_whenCategoryExists() throws Exception {
        // Arrange
        Game game = dataFactory.createGame();
        Category newCategory = dataFactory.createCategory("Party");

        // Act
        ResultActions response = mockMvc.perform(put(GAME_URL, game.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"categoryId": "%s"}
                        """.formatted(newCategory.getId())));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(GAME_NAME))
                .andExpect(jsonPath("$.categoryName").value("Party"));
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenGameHasNoOrder() throws Exception {
        // Arrange
        Game game = dataFactory.createGame();

        // Act
        ResultActions response = mockMvc.perform(delete(GAME_URL, game.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(gameRepository.existsById(game.getId())).isFalse();
    }

    @Test
    void delete_shouldReturn409_whenAnEditionOfGameWasOrdered() throws Exception {
        // Arrange
        Edition edition = dataFactory.createEdition();
        User client = dataFactory.createClient();
        dataFactory.createCommand(client, edition, 1);
        String gameId = edition.getGame().getId();

        // Act
        ResultActions response = mockMvc.perform(delete(GAME_URL, gameId)
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(gameRepository.existsById(gameId)).isTrue();
    }
}
