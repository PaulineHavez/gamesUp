package com.gamesup.author;

import static com.gamesup.IntegrationTestDataFactory.AUTHOR_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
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
import com.gamesup.game.Game;
import com.jayway.jsonpath.JsonPath;

/** Integration tests for the authors and their link to games: real controller, service, security and MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class AuthorIntegrationTest {

    private static final String AUTHORS_URL = "/api/authors";
    private static final String AUTHOR_URL = "/api/authors/{id}";
    private static final String AUTHOR_GAME_URL = "/api/authors/{authorId}/games/{gameId}";
    private static final String GAME_AUTHORS_URL = "/api/games/{gameId}/authors";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private AuthorRepository authorRepository;

    private String adminToken;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
    }

    /** Links the game to the author, as admin. */
    private ResultActions performAddGame(String authorId, String gameId) throws Exception {
        return mockMvc.perform(put(AUTHOR_GAME_URL, authorId, gameId).header(HttpHeaders.AUTHORIZATION, adminToken));
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithoutGames_whenAdminSendsValidName() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(AUTHORS_URL)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Uwe Rosenberg"}
                        """));

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Uwe Rosenberg"))
                .andExpect(jsonPath("$.gameIds", empty()))
                .andReturn();
        String authorId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(authorRepository.existsById(authorId)).isTrue();
    }

    @Test
    void create_shouldReturn400_whenNameIsTooLong() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(AUTHORS_URL)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s"}
                        """.formatted("a".repeat(151))));

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithoutToken_whenAuthorExists() throws Exception {
        // Arrange
        Author author = dataFactory.createAuthor();

        // Act
        ResultActions response = mockMvc.perform(get(AUTHOR_URL, author.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(AUTHOR_NAME));
    }

    @Test
    void getById_shouldReturn404_whenAuthorDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(AUTHOR_URL, "unknown-author"));

        // Assert
        response.andExpect(status().isNotFound());
    }

    // ---------- addGame / getByGame ----------

    @Test
    void addGame_shouldLinkGameToAuthor_whenBothExist() throws Exception {
        // Arrange
        Author author = dataFactory.createAuthor();
        Game game = dataFactory.createGame();

        // Act
        ResultActions response = performAddGame(author.getId(), game.getId());

        // Assert: the link is visible from both sides
        response.andExpect(status().isNoContent());
        mockMvc.perform(get(GAME_AUTHORS_URL, game.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(author.getId())));
        mockMvc.perform(get(AUTHOR_URL, author.getId()))
                .andExpect(jsonPath("$.gameIds", contains(game.getId())));
    }

    @Test
    void addGame_shouldReturn404_whenGameDoesNotExist() throws Exception {
        // Arrange
        Author author = dataFactory.createAuthor();

        // Act
        ResultActions response = performAddGame(author.getId(), "unknown-game");

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void addGame_shouldReturn403_whenUserIsClient() throws Exception {
        // Arrange
        Author author = dataFactory.createAuthor();
        Game game = dataFactory.createGame();
        String clientToken = dataFactory.bearerTokenFor(dataFactory.createClient());

        // Act
        ResultActions response = mockMvc.perform(put(AUTHOR_GAME_URL, author.getId(), game.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert: the request is stopped by security, the game is not linked to the author
        response.andExpect(status().isForbidden());
        assertThat(authorRepository.findByGamesId(game.getId())).isEmpty();
    }

    // ---------- removeGame ----------

    @Test
    void removeGame_shouldUnlinkGameFromAuthor_whenGameIsLinked() throws Exception {
        // Arrange
        Author author = dataFactory.createAuthor();
        Game game = dataFactory.createGame();
        performAddGame(author.getId(), game.getId()).andExpect(status().isNoContent());

        // Act
        ResultActions response = mockMvc.perform(delete(AUTHOR_GAME_URL, author.getId(), game.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        mockMvc.perform(get(GAME_AUTHORS_URL, game.getId()))
                .andExpect(jsonPath("$", empty()));
    }

    // ---------- delete ----------

    @Test
    void delete_shouldRemoveAuthorAndKeepGame_whenAuthorHasGames() throws Exception {
        // Arrange
        Author author = dataFactory.createAuthor();
        Game game = dataFactory.createGame();
        performAddGame(author.getId(), game.getId()).andExpect(status().isNoContent());

        // Act
        ResultActions response = mockMvc.perform(delete(AUTHOR_URL, author.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(authorRepository.existsById(author.getId())).isFalse();
        mockMvc.perform(get("/api/games/{id}", game.getId())).andExpect(status().isOk());
    }
}
