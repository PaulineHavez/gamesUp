package com.gamesup.game;

import static com.gamesup.common.TestDataFactory.CATEGORY_ID;
import static com.gamesup.common.TestDataFactory.CATEGORY_NAME;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.GAME_NAME;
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

import com.gamesup.category.exception.CategoryNotFoundException;
import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.game.dto.CreateGameRequest;
import com.gamesup.game.dto.GameResponse;
import com.gamesup.game.dto.UpdateGameRequest;
import com.gamesup.game.exception.GameHasOrdersException;
import com.gamesup.game.exception.GameNotFoundException;

@ExtendWith(MockitoExtension.class)
class GameControllerTest {

    private static final GameResponse GAME_RESPONSE =
            new GameResponse(GAME_ID, GAME_NAME, CATEGORY_ID, CATEGORY_NAME, FIXED_DATE, FIXED_DATE);

    @Mock
    private GameService gameService;

    @InjectMocks
    private GameController gameController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithLocation_whenCategoryExists() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/games");
        CreateGameRequest request = new CreateGameRequest(GAME_NAME, CATEGORY_ID);
        when(gameService.create(request)).thenReturn(GAME_RESPONSE);

        // Act
        ResponseEntity<GameResponse> response = gameController.create(request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("http://localhost/api/games/" + GAME_ID));
        assertThat(response.getBody()).isEqualTo(GAME_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        CreateGameRequest request = new CreateGameRequest(GAME_NAME, CATEGORY_ID);
        when(gameService.create(request)).thenThrow(new CategoryNotFoundException(CATEGORY_ID));

        // Act & Assert
        assertThatThrownBy(() -> gameController.create(request))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithGame_whenGameExists() {
        // Arrange
        when(gameService.getById(GAME_ID)).thenReturn(GAME_RESPONSE);

        // Act
        ResponseEntity<GameResponse> response = gameController.getById(GAME_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(GAME_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(gameService.getById(GAME_ID)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> gameController.getById(GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<GameResponse> page = new PageImpl<>(List.of(GAME_RESPONSE), pageable, 1);
        when(gameService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<GameResponse>> response = gameController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- getByCategory ----------

    @Test
    void getByCategory_shouldReturn200WithPage_whenCategoryExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<GameResponse> page = new PageImpl<>(List.of(GAME_RESPONSE), pageable, 1);
        when(gameService.getByCategory(CATEGORY_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<GameResponse>> response = gameController.getByCategory(CATEGORY_ID, pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    @Test
    void getByCategory_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(gameService.getByCategory(CATEGORY_ID, pageable)).thenThrow(new CategoryNotFoundException(CATEGORY_ID));

        // Act & Assert
        assertThatThrownBy(() -> gameController.getByCategory(CATEGORY_ID, pageable))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithGame_whenGameExists() {
        // Arrange
        UpdateGameRequest request = new UpdateGameRequest("Catan Junior", null);
        when(gameService.update(GAME_ID, request)).thenReturn(GAME_RESPONSE);

        // Act
        ResponseEntity<GameResponse> response = gameController.update(GAME_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(GAME_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        UpdateGameRequest request = new UpdateGameRequest("Catan Junior", null);
        when(gameService.update(GAME_ID, request)).thenThrow(new GameNotFoundException(GAME_ID));

        // Act & Assert
        assertThatThrownBy(() -> gameController.update(GAME_ID, request))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenGameIsNotOrdered() {
        // Act
        ResponseEntity<Void> response = gameController.delete(GAME_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(gameService).delete(GAME_ID);
    }

    @Test
    void delete_shouldThrowException_whenGameIsOrdered() {
        // Arrange
        doThrow(new GameHasOrdersException(GAME_ID)).when(gameService).delete(GAME_ID);

        // Act & Assert
        assertThatThrownBy(() -> gameController.delete(GAME_ID))
                .isInstanceOf(GameHasOrdersException.class);
    }
}
