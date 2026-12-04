package com.gamesup.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied. The role is changed by a dedicated admin route.
 */
public record UpdateUserRequest(
        @Size(min = 1, max = 100) String lastName,
        @Size(min = 1, max = 100) String firstName,
        @Email @Size(max = 150) String email,
        @Size(min = 8, max = 255) String password,
        @Size(max = 20) String phone) {
}
