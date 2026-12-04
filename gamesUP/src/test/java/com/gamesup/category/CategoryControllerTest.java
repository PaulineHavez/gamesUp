package com.gamesup.category;

import static com.gamesup.common.TestDataFactory.CATEGORY_DESCRIPTION;
import static com.gamesup.common.TestDataFactory.CATEGORY_ID;
import static com.gamesup.common.TestDataFactory.CATEGORY_NAME;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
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

import com.gamesup.category.dto.CategoryResponse;
import com.gamesup.category.dto.CreateCategoryRequest;
import com.gamesup.category.dto.UpdateCategoryRequest;
import com.gamesup.category.exception.CategoryHasGamesException;
import com.gamesup.category.exception.CategoryNameAlreadyUsedException;
import com.gamesup.category.exception.CategoryNotFoundException;
import com.gamesup.common.CurrentHttpRequest;

@ExtendWith(MockitoExtension.class)
class CategoryControllerTest {

    private static final CategoryResponse CATEGORY_RESPONSE =
            new CategoryResponse(CATEGORY_ID, CATEGORY_NAME, CATEGORY_DESCRIPTION, FIXED_DATE, FIXED_DATE);

    @Mock
    private CategoryService categoryService;

    @InjectMocks
    private CategoryController categoryController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithLocation_whenNameIsAvailable() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/categories");
        CreateCategoryRequest request = new CreateCategoryRequest(CATEGORY_NAME, CATEGORY_DESCRIPTION);
        when(categoryService.create(request)).thenReturn(CATEGORY_RESPONSE);

        // Act
        ResponseEntity<CategoryResponse> response = categoryController.create(request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/categories/" + CATEGORY_ID));
        assertThat(response.getBody()).isEqualTo(CATEGORY_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenNameIsAlreadyUsed() {
        // Arrange
        CreateCategoryRequest request = new CreateCategoryRequest(CATEGORY_NAME, CATEGORY_DESCRIPTION);
        when(categoryService.create(request)).thenThrow(new CategoryNameAlreadyUsedException(CATEGORY_NAME));

        // Act & Assert
        assertThatThrownBy(() -> categoryController.create(request))
                .isInstanceOf(CategoryNameAlreadyUsedException.class);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithCategory_whenCategoryExists() {
        // Arrange
        when(categoryService.getById(CATEGORY_ID)).thenReturn(CATEGORY_RESPONSE);

        // Act
        ResponseEntity<CategoryResponse> response = categoryController.getById(CATEGORY_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(CATEGORY_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        when(categoryService.getById(CATEGORY_ID)).thenThrow(new CategoryNotFoundException(CATEGORY_ID));

        // Act & Assert
        assertThatThrownBy(() -> categoryController.getById(CATEGORY_ID))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<CategoryResponse> page = new PageImpl<>(List.of(CATEGORY_RESPONSE), pageable, 1);
        when(categoryService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<CategoryResponse>> response = categoryController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithCategory_whenCategoryExists() {
        // Arrange
        UpdateCategoryRequest request = new UpdateCategoryRequest(null, "New description");
        when(categoryService.update(CATEGORY_ID, request)).thenReturn(CATEGORY_RESPONSE);

        // Act
        ResponseEntity<CategoryResponse> response = categoryController.update(CATEGORY_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(CATEGORY_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenCategoryDoesNotExist() {
        // Arrange
        UpdateCategoryRequest request = new UpdateCategoryRequest(null, "New description");
        when(categoryService.update(CATEGORY_ID, request)).thenThrow(new CategoryNotFoundException(CATEGORY_ID));

        // Act & Assert
        assertThatThrownBy(() -> categoryController.update(CATEGORY_ID, request))
                .isInstanceOf(CategoryNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenCategoryHasNoGame() {
        // Act
        ResponseEntity<Void> response = categoryController.delete(CATEGORY_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(categoryService).delete(CATEGORY_ID);
    }

    @Test
    void delete_shouldThrowException_whenCategoryHasGames() {
        // Arrange
        doThrow(new CategoryHasGamesException(CATEGORY_ID)).when(categoryService).delete(CATEGORY_ID);

        // Act & Assert
        assertThatThrownBy(() -> categoryController.delete(CATEGORY_ID))
                .isInstanceOf(CategoryHasGamesException.class);
    }
}
