package com.gamesup.note;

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
import com.gamesup.game.Game;
import com.gamesup.user.User;
import com.jayway.jsonpath.JsonPath;

/**
 * Integration tests for the notes (reviews of a game): public reading, writing by any signed-in user,
 * changes of one's own notes under /api/me/notes, and moderation by an admin under /api/notes.
 * Real controllers, service, security and MySQL container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class NoteIntegrationTest {

    private static final String GAME_NOTES_URL = "/api/games/{gameId}/notes";
    private static final String NOTE_URL = "/api/notes/{id}";
    private static final String MY_NOTES_URL = "/api/me/notes";
    private static final String MY_NOTE_URL = "/api/me/notes/{id}";
    private static final String UPDATE_BODY = """
            {"content": "Even better after a few games"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private NoteRepository noteRepository;

    private User client;
    private User otherClient;
    private String clientToken;
    private String otherClientToken;
    private String adminToken;
    private Game game;

    @BeforeEach
    void setUp() {
        client = dataFactory.createClient();
        otherClient = dataFactory.createOtherClient();
        clientToken = dataFactory.bearerTokenFor(client);
        otherClientToken = dataFactory.bearerTokenFor(otherClient);
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
        game = dataFactory.createGame();
    }

    /** Sends a change of the note under the given URL, with the given token. */
    private ResultActions performUpdate(String url, String noteId, String token) throws Exception {
        return mockMvc.perform(put(url, noteId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(UPDATE_BODY));
    }

    /** Returns the content stored in the database for the note. */
    private String findStoredContent(Note note) {
        return noteRepository.findById(note.getId()).orElseThrow().getContent();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithTokenUserAsAuthor_whenUserIsSignedIn() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(GAME_NOTES_URL, game.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "A great game"}
                        """));

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(client.getId()))
                .andExpect(jsonPath("$.gameId").value(game.getId()))
                .andReturn();
        String noteId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("http://localhost/api/notes/" + noteId);
        assertThat(noteRepository.findByIdAndUserId(noteId, client.getId())).isPresent();
    }

    @Test
    void create_shouldIgnoreUserIdOfBody_whenBodyNamesAnotherUser() throws Exception {
        // Act: the author always comes from the token, a userId in the body is ignored
        ResultActions response = mockMvc.perform(post(GAME_NOTES_URL, game.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "A great game", "userId": "%s"}
                        """.formatted(otherClient.getId())));

        // Assert
        response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(client.getId()));
    }

    @Test
    void create_shouldReturn401_whenTokenIsMissing() throws Exception {
        // Arrange
        long noteCountBefore = noteRepository.count();

        // Act
        ResultActions response = mockMvc.perform(post(GAME_NOTES_URL, game.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "A great game"}
                        """));

        // Assert: the request is stopped by security, no note is saved
        response.andExpect(status().isUnauthorized());
        assertThat(noteRepository.count()).isEqualTo(noteCountBefore);
    }

    @Test
    void create_shouldReturn404_whenGameDoesNotExist() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(GAME_NOTES_URL, "unknown-game")
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": "A great game"}
                        """));

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void create_shouldReturn400_whenContentIsBlank() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(GAME_NOTES_URL, game.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"content": " "}
                        """));

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.content").exists());
    }

    // ---------- public reading ----------

    @Test
    void getByGame_shouldReturnNotesOfGameWithoutToken() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = mockMvc.perform(get(GAME_NOTES_URL, game.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(note.getId())));
    }

    @Test
    void getByUser_shouldReturnNotesOfUserWithoutToken() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);
        dataFactory.createNote(otherClient, game);

        // Act
        ResultActions response = mockMvc.perform(get("/api/users/{userId}/notes", client.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(note.getId())));
    }

    @Test
    void getById_shouldReturn200WithoutToken_whenNoteExists() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = mockMvc.perform(get(NOTE_URL, note.getId()));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("A great game"));
    }

    // ---------- own notes: /api/me/notes ----------

    @Test
    void getAllOwn_shouldReturnOnlyNotesOfTokenUser() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);
        dataFactory.createNote(otherClient, game);

        // Act
        ResultActions response = mockMvc.perform(get(MY_NOTES_URL).header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(note.getId())));
    }

    @Test
    void updateOwn_shouldReturn200WithNewContent_whenNoteBelongsToTokenUser() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = performUpdate(MY_NOTE_URL, note.getId(), clientToken);

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Even better after a few games"));
    }

    @Test
    void updateOwn_shouldReturn404AndKeepContent_whenNoteBelongsToAnotherUser() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = performUpdate(MY_NOTE_URL, note.getId(), otherClientToken);

        // Assert
        response.andExpect(status().isNotFound());
        assertThat(findStoredContent(note)).isEqualTo("A great game");
    }

    @Test
    void deleteOwn_shouldReturn204_whenNoteBelongsToTokenUser() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = mockMvc.perform(delete(MY_NOTE_URL, note.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(noteRepository.existsById(note.getId())).isFalse();
    }

    @Test
    void deleteOwn_shouldReturn404AndKeepNote_whenNoteBelongsToAnotherUser() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = mockMvc.perform(delete(MY_NOTE_URL, note.getId())
                .header(HttpHeaders.AUTHORIZATION, otherClientToken));

        // Assert
        response.andExpect(status().isNotFound());
        assertThat(noteRepository.existsById(note.getId())).isTrue();
    }

    // ---------- moderation: /api/notes/{id} ----------

    @Test
    void update_shouldLetAdminChangeAnyNote() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = performUpdate(NOTE_URL, note.getId(), adminToken);

        // Assert: the author does not change
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Even better after a few games"))
                .andExpect(jsonPath("$.userId").value(client.getId()));
    }

    @Test
    void update_shouldReturn403_whenClientAuthorUsesModerationRoute() throws Exception {
        // Arrange: even the author must use /api/me/notes
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = performUpdate(NOTE_URL, note.getId(), clientToken);

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(findStoredContent(note)).isEqualTo("A great game");
    }

    @Test
    void delete_shouldLetAdminDeleteAnyNote() throws Exception {
        // Arrange
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = mockMvc.perform(delete(NOTE_URL, note.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(noteRepository.existsById(note.getId())).isFalse();
    }

    @Test
    void delete_shouldReturn403_whenClientAuthorUsesModerationRoute() throws Exception {
        // Arrange: even the author must use /api/me/notes
        Note note = dataFactory.createNote(client, game);

        // Act
        ResultActions response = mockMvc.perform(delete(NOTE_URL, note.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(noteRepository.existsById(note.getId())).isTrue();
    }
}
