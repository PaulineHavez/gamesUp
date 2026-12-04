package com.gamesup.user.dto;

import com.gamesup.user.Role;

import jakarta.validation.constraints.NotNull;

/** New role of a user: only an admin can change it. */
public record UpdateUserRoleRequest(
        @NotNull Role role) {
}
