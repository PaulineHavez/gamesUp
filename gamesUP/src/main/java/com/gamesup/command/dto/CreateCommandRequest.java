package com.gamesup.command.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

/**
 * TODO: take the user from the JWT once Spring Security is set up, instead of the body.
 */
public record CreateCommandRequest(
        @NotBlank String userId,
        @NotEmpty List<@Valid CommandLineRequest> lines) {
}
