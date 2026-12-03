package com.gamesup.category;

import static com.gamesup.TestDataFactory.CATEGORY_DESCRIPTION;
import static com.gamesup.TestDataFactory.CATEGORY_ID;
import static com.gamesup.TestDataFactory.CATEGORY_NAME;
import static com.gamesup.TestDataFactory.FIXED_DATE;
import static com.gamesup.TestDataFactory.createCategory;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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

import com.gamesup.category.dto.CategoryResponse;
import com.gamesup.category.dto.CreateCategoryRequest;
import com.gamesup.category.dto.UpdateCategoryRequest;
import com.gamesup.category.exception.CategoryHasGamesException;
import com.gamesup.category.exception.CategoryNameAlreadyUsedException;
import com.gamesup.category.exception.CategoryNotFoundException;
import com.gamesup.game.GameRepository;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private GameRepository gameRepository;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final CategoryMapper categoryMapper = new CategoryMapper();

    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        categoryService = new CategoryService(categoryRepository, categoryMapper, gameRepository);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveCategory_whenNameIsAvailable() {
        // Arrange
        CreateCategoryRequest request = new CreateCategoryRequest(CATEGORY_NAME, CATEGORY_DESCRIPTION);
        when(categoryRepository.existsByName(CATEGORY_NAME)).thenReturn(false);
        when(categoryRepository.saveAndFlush(any(Category.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CategoryResponse result = categoryService.create(request);

        // Assert
        ArgumentCaptor<Category> savedCategory = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).saveAndFlush(savedCategory.capture());
        assertThat(savedCategory.getValue().getName()).isEqualTo(CATEGORY_NAME);
        assertThat(savedCategory.getValue().getDescription()).isEqualTo(CATEGORY_DESCRIPTION);
        assertThat(result.name()).isEqualTo(CATEGORY_NAME);
        assertThat(result.description()).isEqualTo(CATEGORY_DESCRIPTION);
    }

    @Test
    void create_shouldThrowException_whenNameIsAlreadyUsed() {
        // Arrange
        CreateCategoryRequest request = new CreateCategoryRequest(CATEGORY_NAME, CATEGORY_DESCRIPTION);
        when(categoryRepository.existsByName(CATEGORY_NAME)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> categoryService.create(request))
                .isInstanceOf(CategoryNameAlreadyUsedException.class)
                .hasMessageContaining(CATEGORY_NAME);
        verify(categoryRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnCategory_whenCategoryExists() {
        // Arrange
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(createCategory()));

        // Act
        CategoryResponse result = categoryService.getById(CATEGORY_ID);

        // Assert
        assertThat(result).isEqualTo(
                new CategoryResponse(CATEGORY_ID, CATEGORY_NAME, CATEGORY_DESCRIPTION, FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> categoryService.getById(CATEGORY_ID))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessageContaining(CATEGORY_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(categoryRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(createCategory()), pageable, 1));

        // Act
        Page<CategoryResponse> result = categoryService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(CategoryResponse::id).containsExactly(CATEGORY_ID);
        assertThat(result.getContent()).extracting(CategoryResponse::name).containsExactly(CATEGORY_NAME);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoCategory() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(categoryRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<CategoryResponse> result = categoryService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- update ----------

    @Test
    void update_shouldApplyChanges_whenNewNameIsAvailable() {
        // Arrange
        String newName = "Party";
        UpdateCategoryRequest request = new UpdateCategoryRequest(newName, "Games to play in a group");
        Category category = createCategory();
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByName(newName)).thenReturn(false);
        when(categoryRepository.saveAndFlush(category)).thenReturn(category);

        // Act
        CategoryResponse result = categoryService.update(CATEGORY_ID, request);

        // Assert
        assertThat(result.name()).isEqualTo(newName);
        assertThat(result.description()).isEqualTo("Games to play in a group");
    }

    @Test
    void update_shouldNotCheckName_whenNameIsUnchanged() {
        // Arrange
        UpdateCategoryRequest request = new UpdateCategoryRequest(CATEGORY_NAME, null);
        Category category = createCategory();
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category));
        when(categoryRepository.saveAndFlush(category)).thenReturn(category);

        // Act
        CategoryResponse result = categoryService.update(CATEGORY_ID, request);

        // Assert
        assertThat(result.name()).isEqualTo(CATEGORY_NAME);
        verify(categoryRepository, never()).existsByName(anyString());
    }

    @Test
    void update_shouldKeepCurrentValues_whenFieldsAreNull() {
        // Arrange
        UpdateCategoryRequest request = new UpdateCategoryRequest(null, null);
        Category category = createCategory();
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category));
        when(categoryRepository.saveAndFlush(category)).thenReturn(category);

        // Act
        CategoryResponse result = categoryService.update(CATEGORY_ID, request);

        // Assert
        assertThat(result.name()).isEqualTo(CATEGORY_NAME);
        assertThat(result.description()).isEqualTo(CATEGORY_DESCRIPTION);
        verify(categoryRepository, never()).existsByName(anyString());
    }

    @Test
    void update_shouldThrowException_whenNewNameIsAlreadyUsed() {
        // Arrange
        String takenName = "Party";
        UpdateCategoryRequest request = new UpdateCategoryRequest(takenName, "New description");
        Category category = createCategory();
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category));
        when(categoryRepository.existsByName(takenName)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> categoryService.update(CATEGORY_ID, request))
                .isInstanceOf(CategoryNameAlreadyUsedException.class)
                .hasMessageContaining(takenName);
        assertThat(category.getName()).isEqualTo(CATEGORY_NAME);
        assertThat(category.getDescription()).isEqualTo(CATEGORY_DESCRIPTION);
    }

    @Test
    void update_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        UpdateCategoryRequest request = new UpdateCategoryRequest("Party", null);
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> categoryService.update(CATEGORY_ID, request))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeleteCategory_whenItHasNoGame() {
        // Arrange
        Category category = createCategory();
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category));
        when(gameRepository.existsByCategoryId(CATEGORY_ID)).thenReturn(false);

        // Act
        categoryService.delete(CATEGORY_ID);

        // Assert
        verify(categoryRepository).delete(category);
    }

    @Test
    void delete_shouldThrowException_whenCategoryHasGames() {
        // Arrange
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(createCategory()));
        when(gameRepository.existsByCategoryId(CATEGORY_ID)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> categoryService.delete(CATEGORY_ID))
                .isInstanceOf(CategoryHasGamesException.class)
                .hasMessageContaining(CATEGORY_ID);
        verify(categoryRepository, never()).delete(any(Category.class));
    }

    @Test
    void delete_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> categoryService.delete(CATEGORY_ID))
                .isInstanceOf(CategoryNotFoundException.class);
        verify(gameRepository, never()).existsByCategoryId(anyString());
        verify(categoryRepository, never()).delete(any(Category.class));
    }

    // ---------- findCategoryOrThrow ----------

    @Test
    void findCategoryOrThrow_shouldReturnEntity_whenCategoryExists() {
        // Arrange
        Category category = createCategory();
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(category));

        // Act
        Category result = categoryService.findCategoryOrThrow(CATEGORY_ID);

        // Assert
        assertThat(result).isSameAs(category);
    }

    @Test
    void findCategoryOrThrow_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> categoryService.findCategoryOrThrow(CATEGORY_ID))
                .isInstanceOf(CategoryNotFoundException.class)
                .hasMessageContaining(CATEGORY_ID);
    }
}
