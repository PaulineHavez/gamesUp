package com.gamesup.publisher.dto;

import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record UpdatePublisherRequest(
        @Size(min = 1, max = 150) String name,
        @Size(min = 1, max = 50) String siretNumber) {
}
