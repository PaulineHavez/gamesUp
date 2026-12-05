package com.gamesup.game;

import static com.gamesup.common.TestDataFactory.CATEGORY_ID;
import static com.gamesup.common.TestDataFactory.CATEGORY_NAME;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.GAME_ID;
import static com.gamesup.common.TestDataFactory.GAME_NAME;
import static com.gamesup.common.TestDataFactory.createCategory;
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

import com.gamesup.category.Category;
import com.gamesup.category.CategoryService;
import com.gamesup.category.exception.CategoryNotFoundException;
import com.gamesup.purchase.PurchaseLineRepository;
import com.gamesup.game.dto.CreateGameRequest;
import com.gamesup.game.dto.GameResponse;
import com.gamesup.game.dto.UpdateGameRequest;
import com.gamesup.game.exception.GameHasOrdersException;
import com.gamesup.game.exception.GameNotFoundException;

@ExtendWith(MockitoExtension.class)
class GameServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private CategoryService categoryService;

    @Mock
    private PurchaseLineRepository purchaseLineRepository;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final GameMapper gameMapper = new GameMapper();

    private GameService gameService;

    @BeforeEach
    void setUp() {
        gameService = new GameService(gameRepository, gameMapper, categoryService, purchaseLineRepository);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveGameWithItsCategory_whenCategoryExists() {
        // Arrange
        CreateGameRequest request = new CreateGameRequest(GAME_NAME, CATEGORY_ID);
        Category category = createCategory();
        when(categoryService.findCategoryOrThrow(CATEGORY_ID)).thenReturn(category);
        when(gameRepository.saveAndFlush(any(Game.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        GameResponse result = gameService.create(request);

        // Assert
        ArgumentCaptor<Game> savedGame = ArgumentCaptor.forClass(Game.class);
        verify(gameRepository).saveAndFlush(savedGame.capture());
        assertThat(savedGame.getValue().getName()).isEqualTo(GAME_NAME);
        assertThat(savedGame.getValue().getCategory()).isSameAs(category);
        assertThat(result.name()).isEqualTo(GAME_NAME);
        assertThat(result.categoryId()).isEqualTo(CATEGORY_ID);
        assertThat(result.categoryName()).isEqualTo(CATEGORY_NAME);
    }

    @Test
    void create_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        CreateGameRequest request = new CreateGameRequest(GAME_NAME, CATEGORY_ID);
        when(categoryService.findCategoryOrThrow(CATEGORY_ID))
                .thenThrow(new CategoryNotFoundException(CATEGORY_ID));

        // Act & Assert
        assertThatThrownBy(() -> gameService.create(request))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessageContaining(CATEGORY_ID);
        verify(gameRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnGame_whenGameExists() {
        // Arrange
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(createGame()));

        // Act
        GameResponse result = gameService.getById(GAME_ID);

        // Assert
        assertThat(result).isEqualTo(new GameResponse(GAME_ID, GAME_NAME, CATEGORY_ID, CATEGORY_NAME,
                FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> gameService.getById(GAME_ID))
                .isInstanceOf(GameNotFoundException.class)
                .hasMessageContaining(GAME_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(gameRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(createGame()), pageable, 1));

        // Act
        Page<GameResponse> result = gameService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(GameResponse::id).containsExactly(GAME_ID);
        assertThat(result.getContent()).extracting(GameResponse::categoryName).containsExactly(CATEGORY_NAME);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoGame() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(gameRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<GameResponse> result = gameService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- getByCategory ----------

    @Test
    void getByCategory_shouldReturnGamesOfCategory_whenCategoryExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(categoryService.findCategoryOrThrow(CATEGORY_ID)).thenReturn(createCategory());
        when(gameRepository.findByCategoryId(CATEGORY_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(createGame()), pageable, 1));

        // Act
        Page<GameResponse> result = gameService.getByCategory(CATEGORY_ID, pageable);

        // Assert
        assertThat(result.getContent()).extracting(GameResponse::id).containsExactly(GAME_ID);
        assertThat(result.getContent()).extracting(GameResponse::categoryId).containsExactly(CATEGORY_ID);
    }

    @Test
    void getByCategory_shouldReturnEmptyPage_whenCategoryHasNoGame() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(categoryService.findCategoryOrThrow(CATEGORY_ID)).thenReturn(createCategory());
        when(gameRepository.findByCategoryId(CATEGORY_ID, pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<GameResponse> result = gameService.getByCategory(CATEGORY_ID, pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
    }

    @Test
    void getByCategory_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(categoryService.findCategoryOrThrow(CATEGORY_ID))
                .thenThrow(new CategoryNotFoundException(CATEGORY_ID));

        // Act & Assert
        // An unknown category gives a 404 instead of an empty page
        assertThatThrownBy(() -> gameService.getByCategory(CATEGORY_ID, pageable))
                .isInstanceOf(CategoryNotFoundException.class);
        verify(gameRepository, never()).findByCategoryId(anyString(), any(Pageable.class));
    }

    // ---------- update ----------

    @Test
    void update_shouldChangeNameAndCategory_whenNewCategoryExists() {
        // Arrange
        String newCategoryId = "category-2";
        Category newCategory = new Category(newCategoryId, "Party", "Games to play in a group",
                FIXED_DATE, FIXED_DATE);
        UpdateGameRequest request = new UpdateGameRequest("Catan Junior", newCategoryId);
        Game game = createGame();
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(game));
        when(categoryService.findCategoryOrThrow(newCategoryId)).thenReturn(newCategory);

        // Act
        GameResponse result = gameService.update(GAME_ID, request);

        // Assert
        verify(gameRepository).flush();
        assertThat(game.getCategory()).isSameAs(newCategory);
        assertThat(result.name()).isEqualTo("Catan Junior");
        assertThat(result.categoryId()).isEqualTo(newCategoryId);
        assertThat(result.categoryName()).isEqualTo("Party");
    }

    @Test
    void update_shouldKeepCategory_whenCategoryIdIsNull() {
        // Arrange
        UpdateGameRequest request = new UpdateGameRequest("Catan Junior", null);
        Game game = createGame();
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(game));

        // Act
        GameResponse result = gameService.update(GAME_ID, request);

        // Assert
        verify(gameRepository).flush();
        assertThat(result.name()).isEqualTo("Catan Junior");
        assertThat(result.categoryId()).isEqualTo(CATEGORY_ID);
        verifyNoInteractions(categoryService);
    }

    @Test
    void update_shouldKeepName_whenNameIsNull() {
        // Arrange
        UpdateGameRequest request = new UpdateGameRequest(null, null);
        Game game = createGame();
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(game));

        // Act
        GameResponse result = gameService.update(GAME_ID, request);

        // Assert
        verify(gameRepository).flush();
        assertThat(result.name()).isEqualTo(GAME_NAME);
        assertThat(result.categoryId()).isEqualTo(CATEGORY_ID);
    }

    @Test
    void update_shouldThrowException_whenNewCategoryDoesNotExist() {
        // Arrange
        String unknownCategoryId = "unknown-category";
        UpdateGameRequest request = new UpdateGameRequest("Catan Junior", unknownCategoryId);
        Game game = createGame();
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(game));
        when(categoryService.findCategoryOrThrow(unknownCategoryId))
                .thenThrow(new CategoryNotFoundException(unknownCategoryId));

        // Act & Assert
        assertThatThrownBy(() -> gameService.update(GAME_ID, request))
                .isInstanceOf(CategoryNotFoundException.class);
        assertThat(game.getName()).isEqualTo(GAME_NAME);
        verify(gameRepository, never()).flush();
    }

    @Test
    void update_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        UpdateGameRequest request = new UpdateGameRequest("Catan Junior", null);
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> gameService.update(GAME_ID, request))
                .isInstanceOf(GameNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeleteGame_whenNoEditionIsOrdered() {
        // Arrange
        Game game = createGame();
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(game));
        when(purchaseLineRepository.existsByEditionGameId(GAME_ID)).thenReturn(false);

        // Act
        gameService.delete(GAME_ID);

        // Assert
        verify(gameRepository).delete(game);
    }

    @Test
    void delete_shouldThrowException_whenAnEditionIsOrdered() {
        // Arrange
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(createGame()));
        when(purchaseLineRepository.existsByEditionGameId(GAME_ID)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> gameService.delete(GAME_ID))
                .isInstanceOf(GameHasOrdersException.class)
                .hasMessageContaining(GAME_ID);
        verify(gameRepository, never()).delete(any(Game.class));
    }

    @Test
    void delete_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> gameService.delete(GAME_ID))
                .isInstanceOf(GameNotFoundException.class);
        verify(purchaseLineRepository, never()).existsByEditionGameId(anyString());
        verify(gameRepository, never()).delete(any(Game.class));
    }

    // ---------- findGameOrThrow ----------

    @Test
    void findGameOrThrow_shouldReturnEntity_whenGameExists() {
        // Arrange
        Game game = createGame();
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.of(game));

        // Act
        Game result = gameService.findGameOrThrow(GAME_ID);

        // Assert
        assertThat(result).isSameAs(game);
    }

    @Test
    void findGameOrThrow_shouldThrowException_whenGameDoesNotExist() {
        // Arrange
        when(gameRepository.findById(GAME_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> gameService.findGameOrThrow(GAME_ID))
                .isInstanceOf(GameNotFoundException.class)
                .hasMessageContaining(GAME_ID);
    }
}
