package com.gamesup.author.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AuthorResponse(
        String id,
        String name,
        List<String> gameIds,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
