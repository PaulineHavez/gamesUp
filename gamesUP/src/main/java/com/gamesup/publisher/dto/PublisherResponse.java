package com.gamesup.publisher.dto;

import java.time.LocalDateTime;

public record PublisherResponse(
        String id,
        String name,
        String siretNumber,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
