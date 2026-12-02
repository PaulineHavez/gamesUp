package com.gamesup.user.dto;

import java.time.LocalDateTime;

import com.gamesup.user.Role;

/**
 * API response: never contains the password.
 */
public record UserResponse(
        String id,
        String lastName,
        String firstName,
        String email,
        Role role,
        String phone,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
