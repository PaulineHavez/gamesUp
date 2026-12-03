package com.gamesup.game.dto;

import java.math.BigDecimal;

import com.gamesup.game.PriceUnit;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied. The game of an edition cannot change.
 */
public record UpdateEditionRequest(
        @Size(min = 1, max = 50) String language,
        @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal price,
        PriceUnit priceUnit,
        @Size(min = 1, max = 17) @Pattern(regexp = "[0-9-]+", message = "must contain only digits and hyphens") String ean,
        @Size(min = 1) String publisherId) {
}
