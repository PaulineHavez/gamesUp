package com.gamesup.note.dto;

import java.time.LocalDateTime;

public record NoteResponse(
        String id,
        String content,
        String userId,
        String gameId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
