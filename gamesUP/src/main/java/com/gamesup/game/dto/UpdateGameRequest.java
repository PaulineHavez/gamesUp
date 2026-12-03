package com.gamesup.game.dto;

import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record UpdateGameRequest(
        @Size(min = 1, max = 150) String name,
        @Size(min = 1) String categoryId) {
}
