package com.gamesup.command.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

/** New command of the signed-in user: the user comes from the access token, never from the body. */
public record CreateCommandRequest(
        @NotEmpty List<@Valid CommandLineRequest> lines) {
}
