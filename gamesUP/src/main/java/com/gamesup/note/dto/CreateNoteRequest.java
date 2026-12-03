package com.gamesup.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The game is given by the URL (/api/games/{gameId}/notes).
 * TODO: take the user from the JWT once Spring Security is set up, instead of the body.
 */
public record CreateNoteRequest(
        @NotBlank String userId,
        @NotBlank @Size(max = 2000) String content) {
}
