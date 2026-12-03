package com.gamesup.category.dto;

import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record UpdateCategoryRequest(
        @Size(min = 1, max = 100) String name,
        @Size(min = 1, max = 500) String description) {
}
