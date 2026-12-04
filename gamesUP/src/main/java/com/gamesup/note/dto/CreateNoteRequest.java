package com.gamesup.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * New review: the game is given by the URL (/api/games/{gameId}/notes),
 * the author comes from the access token, never from the body.
 */
public record CreateNoteRequest(
        @NotBlank @Size(max = 2000) String content) {
}
