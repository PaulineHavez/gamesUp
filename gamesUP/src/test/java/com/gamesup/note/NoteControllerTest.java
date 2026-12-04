package com.gamesup.note;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.NOTE_CONTENT;
import static com.gamesup.common.TestDataFactory.NOTE_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createJwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.game.exception.GameNotFoundException;
import com.gamesup.note.dto.CreateNoteRequest;
import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;
import com.gamesup.note.exception.NoteNotFoundException;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class NoteControllerTest {

    private static final NoteResponse NOTE_RESPONSE =
            new NoteResponse(NOTE_ID, NOTE_CONTENT, USER_ID, GAME_ID, FIXED_DATE, FIXED_DATE);

    @Mock
    private NoteService noteService;

    @InjectMocks
    private NoteController noteController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveNoteOfTokenUserAndReturn201_whenGameExists() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/games/" + GAME_ID + "/notes");
        CreateNoteRequest request = new CreateNoteRequest(NOTE_CONTENT);
        when(noteService.create(GAME_ID, USER_ID, request)).thenReturn(NOTE_RESPONSE);

        // Act
        ResponseEntity<NoteResponse> response = noteController.create(createJwt(USER_ID), GAME_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        // The note is then addressed by /api/notes/{id}, not under its game
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("http://localhost/api/notes/" + NOTE_ID));
        assertThat(response.getBody()).isEqualTo(NOTE_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        CreateNoteRequest request = new CreateNoteRequest(NOTE_CONTENT);
        when(noteService.create(GAME_ID, USER_ID, request)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteController.create(createJwt(USER_ID), GAME_ID, request))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- getByGame ----------

    @Test
    void getByGame_shouldReturn200WithPage_whenGameExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<NoteResponse> page = new PageImpl<>(List.of(NOTE_RESPONSE), pageable, 1);
        when(noteService.getByGame(GAME_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<NoteResponse>> response = noteController.getByGame(GAME_ID, pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    @Test
    void getByGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(noteService.getByGame(GAME_ID, pageable)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteController.getByGame(GAME_ID, pageable))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- getByUser ----------

    @Test
    void getByUser_shouldReturn200WithPage_whenUserExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<NoteResponse> page = new PageImpl<>(List.of(NOTE_RESPONSE), pageable, 1);
        when(noteService.getByUser(USER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<NoteResponse>> response = noteController.getByUser(USER_ID, pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    @Test
    void getByUser_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(noteService.getByUser(USER_ID, pageable)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteController.getByUser(USER_ID, pageable))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithNote_whenNoteExists() {
        // Arrange
        when(noteService.getById(NOTE_ID)).thenReturn(NOTE_RESPONSE);

        // Act
        ResponseEntity<NoteResponse> response = noteController.getById(NOTE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(NOTE_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenNoteDoesNotExist() {
        // Arrange
        when(noteService.getById(NOTE_ID)).thenThrow(new NoteNotFoundException(NOTE_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteController.getById(NOTE_ID))
                .isInstanceOf(NoteNotFoundException.class);
    }

    // ---------- update (moderation) ----------

    @Test
    void update_shouldReturn200WithNote_whenNoteExists() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Moderated content");
        when(noteService.update(NOTE_ID, request)).thenReturn(NOTE_RESPONSE);

        // Act
        ResponseEntity<NoteResponse> response = noteController.update(NOTE_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(NOTE_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenNoteDoesNotExist() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Moderated content");
        when(noteService.update(NOTE_ID, request)).thenThrow(new NoteNotFoundException(NOTE_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteController.update(NOTE_ID, request))
                .isInstanceOf(NoteNotFoundException.class);
    }

    // ---------- delete (moderation) ----------

    @Test
    void delete_shouldReturn204_whenNoteExists() {
        // Act
        ResponseEntity<Void> response = noteController.delete(NOTE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(noteService).delete(NOTE_ID);
    }

    @Test
    void delete_shouldThrowException_whenNoteDoesNotExist() {
        // Arrange
        doThrow(new NoteNotFoundException(NOTE_ID)).when(noteService).delete(NOTE_ID);

        // Act & Assert
        assertThatThrownBy(() -> noteController.delete(NOTE_ID))
                .isInstanceOf(NoteNotFoundException.class);
    }
}
