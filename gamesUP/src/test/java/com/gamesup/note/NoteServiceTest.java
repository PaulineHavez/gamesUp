package com.gamesup.note;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.NOTE_CONTENT;
import static com.gamesup.common.TestDataFactory.NOTE_ID;
import static com.gamesup.common.TestDataFactory.OTHER_USER_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createGame;
import static com.gamesup.common.TestDataFactory.createNote;
import static com.gamesup.common.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.gamesup.game.Game;
import com.gamesup.game.GameService;
import com.gamesup.game.exception.GameNotFoundException;
import com.gamesup.note.dto.CreateNoteRequest;
import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;
import com.gamesup.note.exception.NoteNotFoundException;
import com.gamesup.user.User;
import com.gamesup.user.UserService;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class NoteServiceTest {

    @Mock
    private NoteRepository noteRepository;

    @Mock
    private UserService userService;

    @Mock
    private GameService gameService;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final NoteMapper noteMapper = new NoteMapper();

    private NoteService noteService;

    @BeforeEach
    void setUp() {
        noteService = new NoteService(noteRepository, noteMapper, userService, gameService);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveNote_whenGameAndUserExist() {
        // Arrange
        CreateNoteRequest request = new CreateNoteRequest(NOTE_CONTENT);
        Game game = createGame();
        User user = createUser();
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(game);
        when(userService.findUserOrThrow(USER_ID)).thenReturn(user);
        when(noteRepository.saveAndFlush(any(Note.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        NoteResponse result = noteService.create(GAME_ID, USER_ID, request);

        // Assert
        ArgumentCaptor<Note> savedNote = ArgumentCaptor.forClass(Note.class);
        verify(noteRepository).saveAndFlush(savedNote.capture());
        assertThat(savedNote.getValue().getUser()).isSameAs(user);
        assertThat(savedNote.getValue().getGame()).isSameAs(game);
        assertThat(result.content()).isEqualTo(NOTE_CONTENT);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.gameId()).isEqualTo(GAME_ID);
    }

    @Test
    void create_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        CreateNoteRequest request = new CreateNoteRequest(NOTE_CONTENT);
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteService.create(GAME_ID, USER_ID, request))
                .isInstanceOf(GameNotFoundException.class);
        verifyNoInteractions(userService);
        verify(noteRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        CreateNoteRequest request = new CreateNoteRequest(NOTE_CONTENT);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(userService.findUserOrThrow(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteService.create(GAME_ID, USER_ID, request))
                .isInstanceOf(UserNotFoundException.class);
        verify(noteRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnNote_whenNoteExists() {
        // Arrange
        when(noteRepository.findById(NOTE_ID)).thenReturn(Optional.of(createNote()));

        // Act
        NoteResponse result = noteService.getById(NOTE_ID);

        // Assert
        assertThat(result).isEqualTo(new NoteResponse(NOTE_ID, NOTE_CONTENT, USER_ID, GAME_ID, FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenNoteDoesNotExist() {
        // Arrange
        when(noteRepository.findById(NOTE_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> noteService.getById(NOTE_ID))
                .isInstanceOf(NoteNotFoundException.class)
                .hasMessageContaining(NOTE_ID);
    }

    // ---------- getByGame ----------

    @Test
    void getByGame_shouldReturnNotesOfGame_whenGameExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(noteRepository.findByGameId(GAME_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(createNote()), pageable, 1));

        // Act
        Page<NoteResponse> result = noteService.getByGame(GAME_ID, pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(NoteResponse::gameId).containsExactly(GAME_ID);
    }

    @Test
    void getByGame_shouldReturnEmptyPage_whenGameHasNoNote() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame());
        when(noteRepository.findByGameId(GAME_ID, pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<NoteResponse> result = noteService.getByGame(GAME_ID, pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getByGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteService.getByGame(GAME_ID, pageable))
                .isInstanceOf(GameNotFoundException.class);
        verify(noteRepository, never()).findByGameId(anyString(), any(Pageable.class));
    }

    // ---------- getByUser ----------

    @Test
    void getByUser_shouldReturnNotesOfUser_whenUserExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(noteRepository.findByUserId(USER_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(createNote()), pageable, 1));

        // Act
        Page<NoteResponse> result = noteService.getByUser(USER_ID, pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(NoteResponse::userId).containsExactly(USER_ID);
    }

    @Test
    void getByUser_shouldReturnEmptyPage_whenUserHasNoNote() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(noteRepository.findByUserId(USER_ID, pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<NoteResponse> result = noteService.getByUser(USER_ID, pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getByUser_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> noteService.getByUser(USER_ID, pageable))
                .isInstanceOf(UserNotFoundException.class);
        verify(noteRepository, never()).findByUserId(anyString(), any(Pageable.class));
    }

    // ---------- update ----------

    @Test
    void update_shouldChangeContentOnly_whenNoteExists() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Even better after a few games");
        Note note = createNote();
        when(noteRepository.findById(NOTE_ID)).thenReturn(Optional.of(note));

        // Act
        NoteResponse result = noteService.update(NOTE_ID, request);

        // Assert
        verify(noteRepository).flush();
        assertThat(result.content()).isEqualTo("Even better after a few games");
        // A note never changes author or game
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.gameId()).isEqualTo(GAME_ID);
    }

    @Test
    void update_shouldThrowException_whenNoteDoesNotExist() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Even better after a few games");
        when(noteRepository.findById(NOTE_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> noteService.update(NOTE_ID, request))
                .isInstanceOf(NoteNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeleteNote_whenNoteExists() {
        // Arrange
        Note note = createNote();
        when(noteRepository.findById(NOTE_ID)).thenReturn(Optional.of(note));

        // Act
        noteService.delete(NOTE_ID);

        // Assert
        verify(noteRepository).delete(note);
    }

    @Test
    void delete_shouldThrowException_whenNoteDoesNotExist() {
        // Arrange
        when(noteRepository.findById(NOTE_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> noteService.delete(NOTE_ID))
                .isInstanceOf(NoteNotFoundException.class);
        verify(noteRepository, never()).delete(any(Note.class));
    }

    // ---------- updateOwn ----------

    @Test
    void updateOwn_shouldChangeContent_whenNoteBelongsToAuthor() {
        // Arrange
        UpdateNoteRequest request = new UpdateNoteRequest("Even better after a few games");
        when(noteRepository.findByIdAndUserId(NOTE_ID, USER_ID)).thenReturn(Optional.of(createNote()));

        // Act
        NoteResponse result = noteService.updateOwn(USER_ID, NOTE_ID, request);

        // Assert
        assertThat(result.content()).isEqualTo("Even better after a few games");
        assertThat(result.userId()).isEqualTo(USER_ID);
    }

    @Test
    void updateOwn_shouldThrowException_whenNoteBelongsToAnotherUser() {
        // Arrange: the note of USER_ID is not found for OTHER_USER_ID
        UpdateNoteRequest request = new UpdateNoteRequest("Not my note");
        when(noteRepository.findByIdAndUserId(NOTE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> noteService.updateOwn(OTHER_USER_ID, NOTE_ID, request))
                .isInstanceOf(NoteNotFoundException.class)
                .hasMessageContaining(NOTE_ID);
    }

    // ---------- deleteOwn ----------

    @Test
    void deleteOwn_shouldDeleteNote_whenNoteBelongsToAuthor() {
        // Arrange
        Note note = createNote();
        when(noteRepository.findByIdAndUserId(NOTE_ID, USER_ID)).thenReturn(Optional.of(note));

        // Act
        noteService.deleteOwn(USER_ID, NOTE_ID);

        // Assert
        verify(noteRepository).delete(note);
    }

    @Test
    void deleteOwn_shouldThrowException_whenNoteBelongsToAnotherUser() {
        // Arrange: the note of USER_ID is not found for OTHER_USER_ID
        when(noteRepository.findByIdAndUserId(NOTE_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> noteService.deleteOwn(OTHER_USER_ID, NOTE_ID))
                .isInstanceOf(NoteNotFoundException.class);
        verify(noteRepository, never()).delete(any(Note.class));
    }
}
