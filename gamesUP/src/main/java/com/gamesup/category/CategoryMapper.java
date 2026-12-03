package com.gamesup.category;

import org.springframework.stereotype.Component;

import com.gamesup.category.dto.CategoryResponse;
import com.gamesup.category.dto.CreateCategoryRequest;
import com.gamesup.category.dto.UpdateCategoryRequest;

@Component
public class CategoryMapper {

    public Category toEntity(CreateCategoryRequest request) {
        return new Category(null, request.name(), request.description(), null, null);
    }

    /**
     * Copies the non-null fields of a partial update onto the entity.
     * Name uniqueness is checked by CategoryService.
     */
    public void updateEntity(Category category, UpdateCategoryRequest request) {
        if (request.name() != null) {
            category.setName(request.name());
        }
        if (request.description() != null) {
            category.setDescription(request.description());
        }
    }

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(),
                category.getUpdatedAt());
    }
}
