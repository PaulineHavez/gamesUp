package com.gamesup.author;

import static com.gamesup.common.TestDataFactory.AUTHOR_ID;
import static com.gamesup.common.TestDataFactory.AUTHOR_NAME;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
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

import com.gamesup.author.dto.AuthorResponse;
import com.gamesup.author.dto.CreateAuthorRequest;
import com.gamesup.author.dto.UpdateAuthorRequest;
import com.gamesup.author.exception.AuthorNotFoundException;
import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.game.exception.GameNotFoundException;

@ExtendWith(MockitoExtension.class)
class AuthorControllerTest {

    private static final AuthorResponse AUTHOR_RESPONSE =
            new AuthorResponse(AUTHOR_ID, AUTHOR_NAME, List.of(GAME_ID), FIXED_DATE, FIXED_DATE);

    @Mock
    private AuthorService authorService;

    @InjectMocks
    private AuthorController authorController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithLocation_whenAuthorIsCreated() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/authors");
        CreateAuthorRequest request = new CreateAuthorRequest(AUTHOR_NAME);
        when(authorService.create(request)).thenReturn(AUTHOR_RESPONSE);

        // Act
        ResponseEntity<AuthorResponse> response = authorController.create(request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("http://localhost/api/authors/" + AUTHOR_ID));
        assertThat(response.getBody()).isEqualTo(AUTHOR_RESPONSE);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithAuthor_whenAuthorExists() {
        // Arrange
        when(authorService.getById(AUTHOR_ID)).thenReturn(AUTHOR_RESPONSE);

        // Act
        ResponseEntity<AuthorResponse> response = authorController.getById(AUTHOR_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(AUTHOR_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        when(authorService.getById(AUTHOR_ID)).thenThrow(new AuthorNotFoundException(AUTHOR_ID));

        // Act & Assert
        assertThatThrownBy(() -> authorController.getById(AUTHOR_ID))
                .isInstanceOf(AuthorNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<AuthorResponse> page = new PageImpl<>(List.of(AUTHOR_RESPONSE), pageable, 1);
        when(authorService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<AuthorResponse>> response = authorController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- getByGame ----------

    @Test
    void getByGame_shouldReturn200WithAuthors_whenGameExists() {
        // Arrange
        when(authorService.getByGame(GAME_ID)).thenReturn(List.of(AUTHOR_RESPONSE));

        // Act
        ResponseEntity<List<AuthorResponse>> response = authorController.getByGame(GAME_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(AUTHOR_RESPONSE);
    }

    @Test
    void getByGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(authorService.getByGame(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> authorController.getByGame(GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithAuthor_whenAuthorExists() {
        // Arrange
        UpdateAuthorRequest request = new UpdateAuthorRequest(AUTHOR_NAME);
        when(authorService.update(AUTHOR_ID, request)).thenReturn(AUTHOR_RESPONSE);

        // Act
        ResponseEntity<AuthorResponse> response = authorController.update(AUTHOR_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(AUTHOR_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        UpdateAuthorRequest request = new UpdateAuthorRequest(AUTHOR_NAME);
        when(authorService.update(AUTHOR_ID, request)).thenThrow(new AuthorNotFoundException(AUTHOR_ID));

        // Act & Assert
        assertThatThrownBy(() -> authorController.update(AUTHOR_ID, request))
                .isInstanceOf(AuthorNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenAuthorExists() {
        // Act
        ResponseEntity<Void> response = authorController.delete(AUTHOR_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(authorService).delete(AUTHOR_ID);
    }

    @Test
    void delete_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        doThrow(new AuthorNotFoundException(AUTHOR_ID)).when(authorService).delete(AUTHOR_ID);

        // Act & Assert
        assertThatThrownBy(() -> authorController.delete(AUTHOR_ID))
                .isInstanceOf(AuthorNotFoundException.class);
    }

    // ---------- addGame ----------

    @Test
    void addGame_shouldReturn204_whenAuthorAndGameExist() {
        // Act
        ResponseEntity<Void> response = authorController.addGame(AUTHOR_ID, GAME_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(authorService).addGame(AUTHOR_ID, GAME_ID);
    }

    @Test
    void addGame_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        doThrow(new GameNotFoundException(GAME_ID)).when(authorService).addGame(AUTHOR_ID, GAME_ID);

        // Act & Assert
        assertThatThrownBy(() -> authorController.addGame(AUTHOR_ID, GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- removeGame ----------

    @Test
    void removeGame_shouldReturn204_whenAuthorAndGameExist() {
        // Act
        ResponseEntity<Void> response = authorController.removeGame(AUTHOR_ID, GAME_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(authorService).removeGame(AUTHOR_ID, GAME_ID);
    }

    @Test
    void removeGame_shouldThrowException_whenAuthorDoesNotExist() {
        // Arrange
        doThrow(new AuthorNotFoundException(AUTHOR_ID)).when(authorService).removeGame(AUTHOR_ID, GAME_ID);

        // Act & Assert
        assertThatThrownBy(() -> authorController.removeGame(AUTHOR_ID, GAME_ID))
                .isInstanceOf(AuthorNotFoundException.class);
    }
}
