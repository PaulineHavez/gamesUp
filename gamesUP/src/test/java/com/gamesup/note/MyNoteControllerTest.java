package com.gamesup.note;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.NOTE_CONTENT;
import static com.gamesup.common.TestDataFactory.NOTE_ID;
import static com.gamesup.common.TestDataFactory.OTHER_USER_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createJwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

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

import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;
import com.gamesup.note.exception.NoteNotFoundException;

@ExtendWith(MockitoExtension.class)
class MyNoteControllerTest {

    private static final NoteResponse NOTE_RESPONSE =
            new NoteResponse(NOTE_ID, NOTE_CONTENT, USER_ID, GAME_ID, FIXED_DATE, FIXED_DATE);

    @Mock
    private NoteService noteService;

    @InjectMocks
    private MyNoteController myNoteController;

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithNotesOfTokenUser() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<NoteResponse> page = new PageImpl<>(List.of(NOTE_RESPONSE), pageable, 1);
        when(noteService.getByUser(USER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<NoteResponse>> response = myNoteController.getAll(createJwt(USER_ID), pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithNote_whenNoteBelongsToTokenUser() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Even better after a few games");
        when(noteService.updateOwn(USER_ID, NOTE_ID, request)).thenReturn(NOTE_RESPONSE);

        // Act
        ResponseEntity<NoteResponse> response = myNoteController.update(createJwt(USER_ID), NOTE_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(NOTE_RESPONSE);
    }

    @Test
    void update_shouldThrowNoteNotFoundException_whenNoteBelongsToAnotherUser() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Not my note");
        when(noteService.updateOwn(OTHER_USER_ID, NOTE_ID, request)).thenThrow(new NoteNotFoundException(NOTE_ID));

        // Act & Assert
        assertThatThrownBy(() -> myNoteController.update(createJwt(OTHER_USER_ID), NOTE_ID, request))
                .isInstanceOf(NoteNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenNoteBelongsToTokenUser() {
        // Act
        ResponseEntity<Void> response = myNoteController.delete(createJwt(USER_ID), NOTE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(noteService).deleteOwn(USER_ID, NOTE_ID);
    }

    @Test
    void delete_shouldThrowNoteNotFoundException_whenNoteBelongsToAnotherUser() {
        // Arrange
        doThrow(new NoteNotFoundException(NOTE_ID)).when(noteService).deleteOwn(OTHER_USER_ID, NOTE_ID);

        // Act & Assert
        assertThatThrownBy(() -> myNoteController.delete(createJwt(OTHER_USER_ID), NOTE_ID))
                .isInstanceOf(NoteNotFoundException.class);
    }
}
