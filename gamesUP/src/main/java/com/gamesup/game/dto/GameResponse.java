package com.gamesup.game.dto;

import java.time.LocalDateTime;

public record GameResponse(
        String id,
        String name,
        String categoryId,
        String categoryName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
