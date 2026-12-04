package com.gamesup.author;

import static com.gamesup.common.TestDataFactory.AUTHOR_ID;
import static com.gamesup.common.TestDataFactory.AUTHOR_NAME;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.createAuthor;
import static com.gamesup.common.TestDataFactory.createGame;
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

import com.gamesup.author.dto.AuthorResponse;
import com.gamesup.author.dto.CreateAuthorRequest;
import com.gamesup.author.dto.UpdateAuthorRequest;
import com.gamesup.author.exception.AuthorNotFoundException;
import com.gamesup.game.Game;
import com.gamesup.game.GameService;
import com.gamesup.game.exception.GameNotFoundException;

@ExtendWith(MockitoExtension.class)
class AuthorServiceTest {

    @Mock
    private AuthorRepository authorRepository;

    @Mock
    private GameService gameService;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final AuthorMapper authorMapper = new AuthorMapper();

    private AuthorService authorService;

    @BeforeEach
    void setUp() {
        authorService = new AuthorService(authorRepository, authorMapper, gameService);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveAuthorWithoutGames() {
        // Arrange
        CreateAuthorRequest request = new CreateAuthorRequest(AUTHOR_NAME);
        when(authorRepository.saveAndFlush(any(Author.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        AuthorResponse result = authorService.create(request);

        // Assert
        ArgumentCaptor<Author> savedAuthor = ArgumentCaptor.forClass(Author.class);
        verify(authorRepository).saveAndFlush(savedAuthor.capture());
        assertThat(savedAuthor.getValue().getName()).isEqualTo(AUTHOR_NAME);
        assertThat(result.name()).isEqualTo(AUTHOR_NAME);
        assertThat(result.gameIds()).isEmpty();
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnAuthorWithSortedGameIds_whenAuthorExists() {
        // Arrange
        Author author = createAuthor();
        author.addGame(createGame("game-2"));
        author.addGame(createGame("game-1"));
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));

        // Act
        AuthorResponse result = authorService.getById(AUTHOR_ID);

        // Assert
        assertThat(result).isEqualTo(new AuthorResponse(AUTHOR_ID, AUTHOR_NAME, List.of("game-1", "game-2"),
                FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authorService.getById(AUTHOR_ID))
                .isInstanceOf(AuthorNotFoundException.class)
                .hasMessageContaining(AUTHOR_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(authorRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(createAuthor()), pageable, 1));

        // Act
        Page<AuthorResponse> result = authorService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(AuthorResponse::id).containsExactly(AUTHOR_ID);
        assertThat(result.getContent()).extracting(AuthorResponse::name).containsExactly(AUTHOR_NAME);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoAuthor() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(authorRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<AuthorResponse> result = authorService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- getByGame ----------

    @Test
    void getByGame_shouldReturnAuthorsOfGame_whenGameExists() {
        // Arrange
        Game game = createGame(GAME_ID);
        Author author = createAuthor();
        author.addGame(game);
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(game);
        when(authorRepository.findByGamesId(GAME_ID)).thenReturn(List.of(author));

        // Act
        List<AuthorResponse> result = authorService.getByGame(GAME_ID);

        // Assert
        assertThat(result).extracting(AuthorResponse::id).containsExactly(AUTHOR_ID);
        assertThat(result.get(0).gameIds()).containsExactly(GAME_ID);
    }

    @Test
    void getByGame_shouldReturnEmptyList_whenGameHasNoAuthor() {
        // Arrange
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame(GAME_ID));
        when(authorRepository.findByGamesId(GAME_ID)).thenReturn(List.of());

        // Act
        List<AuthorResponse> result = authorService.getByGame(GAME_ID);

        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    void getByGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> authorService.getByGame(GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
        verify(authorRepository, never()).findByGamesId(anyString());
    }

    // ---------- update ----------

    @Test
    void update_shouldChangeName_whenAuthorExists() {
        // Arrange
        UpdateAuthorRequest request = new UpdateAuthorRequest("Uwe Rosenberg");
        Author author = createAuthor();
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));

        // Act
        AuthorResponse result = authorService.update(AUTHOR_ID, request);

        // Assert
        verify(authorRepository).flush();
        assertThat(result.name()).isEqualTo("Uwe Rosenberg");
    }

    @Test
    void update_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        UpdateAuthorRequest request = new UpdateAuthorRequest("Uwe Rosenberg");
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authorService.update(AUTHOR_ID, request))
                .isInstanceOf(AuthorNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeleteAuthor_whenAuthorExists() {
        // Arrange
        Author author = createAuthor();
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));

        // Act
        authorService.delete(AUTHOR_ID);

        // Assert
        verify(authorRepository).delete(author);
    }

    @Test
    void delete_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authorService.delete(AUTHOR_ID))
                .isInstanceOf(AuthorNotFoundException.class);
        verify(authorRepository, never()).delete(any(Author.class));
    }

    // ---------- addGame ----------

    @Test
    void addGame_shouldLinkGameToAuthor_whenBothExist() {
        // Arrange
        Author author = createAuthor();
        Game game = createGame(GAME_ID);
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(game);

        // Act
        authorService.addGame(AUTHOR_ID, GAME_ID);

        // Assert
        assertThat(author.getGames()).containsExactly(game);
    }

    @Test
    void addGame_shouldHaveNoEffect_whenGameIsAlreadyLinked() {
        // Arrange
        Author author = createAuthor();
        Game game = createGame(GAME_ID);
        author.addGame(game);
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(game);

        // Act
        authorService.addGame(AUTHOR_ID, GAME_ID);

        // Assert
        assertThat(author.getGames()).containsExactly(game);
    }

    @Test
    void addGame_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authorService.addGame(AUTHOR_ID, GAME_ID))
                .isInstanceOf(AuthorNotFoundException.class);
        verifyNoInteractions(gameService);
    }

    @Test
    void addGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(createAuthor()));
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> authorService.addGame(AUTHOR_ID, GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- removeGame ----------

    @Test
    void removeGame_shouldUnlinkGameFromAuthor_whenGameIsLinked() {
        // Arrange
        Author author = createAuthor();
        Game game = createGame(GAME_ID);
        author.addGame(game);
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(game);

        // Act
        authorService.removeGame(AUTHOR_ID, GAME_ID);

        // Assert
        assertThat(author.getGames()).isEmpty();
    }

    @Test
    void removeGame_shouldHaveNoEffect_whenGameIsNotLinked() {
        // Arrange
        Author author = createAuthor();
        Game otherGame = createGame("game-2");
        author.addGame(otherGame);
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(author));
        when(gameService.findGameOrThrow(GAME_ID)).thenReturn(createGame(GAME_ID));

        // Act
        authorService.removeGame(AUTHOR_ID, GAME_ID);

        // Assert
        assertThat(author.getGames()).containsExactly(otherGame);
    }

    @Test
    void removeGame_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> authorService.removeGame(AUTHOR_ID, GAME_ID))
                .isInstanceOf(AuthorNotFoundException.class);
        verifyNoInteractions(gameService);
    }

    @Test
    void removeGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(authorRepository.findById(AUTHOR_ID)).thenReturn(Optional.of(createAuthor()));
        when(gameService.findGameOrThrow(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> authorService.removeGame(AUTHOR_ID, GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
    }
}
