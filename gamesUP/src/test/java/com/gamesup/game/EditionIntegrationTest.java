package com.gamesup.game;

import static com.gamesup.IntegrationTestDataFactory.EDITION_EAN;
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
import com.gamesup.publisher.Publisher;
import com.jayway.jsonpath.JsonPath;

/** Integration tests for the editions of a game: real controller, service, security and MySQL container. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class EditionIntegrationTest {

    private static final String GAME_EDITIONS_URL = "/api/games/{gameId}/editions";
    private static final String EDITION_URL = "/api/editions/{id}";
    private static final String NEW_EAN = "3558380099999";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private EditionRepository editionRepository;

    private String adminToken;
    private Game game;
    private Publisher publisher;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
        game = dataFactory.createGame();
        publisher = dataFactory.createPublisher();
    }

    /** Sends a creation request as admin for the game of the test, with the given EAN. */
    private ResultActions performCreateAsAdmin(String ean) throws Exception {
        return mockMvc.perform(post(GAME_EDITIONS_URL, game.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"language": "English", "price": 42.50, "ean": "%s", "publisherId": "%s"}
                        """.formatted(ean, publisher.getId())));
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithEditionLocation_whenEanIsNew() throws Exception {
        // Act
        ResultActions response = performCreateAsAdmin(NEW_EAN);

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.gameId").value(game.getId()))
                .andExpect(jsonPath("$.publisherId").value(publisher.getId()))
                .andExpect(jsonPath("$.price").value(42.5))
                // No price unit sent: the default currency is used
                .andExpect(jsonPath("$.priceUnit").value("EUROS"))
                .andReturn();
        String editionId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/editions/" + editionId);
        assertThat(editionRepository.existsByEan(NEW_EAN)).isTrue();
    }

    @Test
    void create_shouldReturn409_whenEanIsAlreadyUsed() throws Exception {
        // Arrange
        dataFactory.createEdition(game, publisher, EDITION_EAN);

        // Act
        ResultActions response = performCreateAsAdmin(EDITION_EAN);

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void create_shouldReturn400_whenEanContainsLetters() throws Exception {
        // Act
        ResultActions response = performCreateAsAdmin("ABC-123");

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.ean").value("must contain only digits and hyphens"));
    }

    @Test
    void create_shouldReturn404_whenGameDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(GAME_EDITIONS_URL, "unknown-game")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"language": "English", "price": 42.50, "ean": "%s", "publisherId": "%s"}
                        """.formatted(NEW_EAN, publisher.getId())));

        // Assert
        response.andExpect(status().isNotFound());
    }

    // ---------- getByGame / getByPublisher / getById ----------

    @Test
    void getByGame_shouldReturnEditionsOfGameWithoutToken() throws Exception {
        // Arrange
        Edition edition = dataFactory.createEdition(game, publisher, EDITION_EAN);

        // Act
        ResultActions response = mockMvc.perform(get(GAME_EDITIONS_URL, game.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(edition.getId())));
    }

    @Test
    void getByPublisher_shouldReturnEditionsOfPublisherWithoutToken() throws Exception {
        // Arrange
        Edition edition = dataFactory.createEdition(game, publisher, EDITION_EAN);

        // Act
        ResultActions response = mockMvc.perform(get("/api/publishers/{publisherId}/editions", publisher.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(edition.getId())));
    }

    @Test
    void getById_shouldReturn404_whenEditionDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(EDITION_URL, "unknown-edition"));

        // Assert
        response.andExpect(status().isNotFound());
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithNewPrice_whenAdminChangesPrice() throws Exception {
        // Arrange
        Edition edition = dataFactory.createEdition(game, publisher, EDITION_EAN);

        // Act
        ResultActions response = mockMvc.perform(put(EDITION_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"price": 29.90}
                        """));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(29.9))
                .andExpect(jsonPath("$.ean").value(EDITION_EAN));
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenEditionWasNeverOrdered() throws Exception {
        // Arrange
        Edition edition = dataFactory.createEdition(game, publisher, EDITION_EAN);

        // Act
        ResultActions response = mockMvc.perform(delete(EDITION_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(editionRepository.existsById(edition.getId())).isFalse();
    }

    @Test
    void delete_shouldReturn409_whenEditionWasOrdered() throws Exception {
        // Arrange
        Edition edition = dataFactory.createEdition(game, publisher, EDITION_EAN);
        dataFactory.createCommand(dataFactory.createClient(), edition, 1);

        // Act
        ResultActions response = mockMvc.perform(delete(EDITION_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(editionRepository.existsById(edition.getId())).isTrue();
    }
}
