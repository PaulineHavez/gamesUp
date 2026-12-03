package com.gamesup.author.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Games are linked afterwards with PUT /api/authors/{authorId}/games/{gameId}.
 */
public record CreateAuthorRequest(
        @NotBlank @Size(max = 150) String name) {
}
