package com.gamesup.user.dto;

import com.gamesup.user.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record UpdateUserRequest(
        @Size(min = 1, max = 100) String lastName,
        @Size(min = 1, max = 100) String firstName,
        @Email @Size(max = 150) String email,
        @Size(min = 8, max = 255) String password,
        Role role,
        @Size(max = 20) String phone) {
}
