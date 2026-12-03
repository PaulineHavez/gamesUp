package com.gamesup.game.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateGameRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank String categoryId) {
}
