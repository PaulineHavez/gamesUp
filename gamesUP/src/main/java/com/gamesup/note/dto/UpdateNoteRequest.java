package com.gamesup.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Only the content of a note can change: its user and game are fixed.
 */
public record UpdateNoteRequest(
        @NotBlank @Size(max = 2000) String content) {
}
