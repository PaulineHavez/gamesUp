package com.gamesup.game.dto;

import java.math.BigDecimal;

import com.gamesup.game.PriceUnit;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The game is given by the URL (/api/games/{gameId}/editions). priceUnit defaults to EUROS.
 */
public record CreateEditionRequest(
        @NotBlank @Size(max = 50) String language,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        PriceUnit priceUnit,
        @NotBlank @Size(max = 17) @Pattern(regexp = "[0-9-]+", message = "must contain only digits and hyphens") String ean,
        @NotBlank String publisherId) {
}
