package com.gamesup.publisher.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePublisherRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 50) String siretNumber) {
}
