package com.gamesup.stock.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Relative change: positive to add items, negative to remove them.
 * Status (AVAILABLE / UNAVAILABLE) follows the quantity, it is never sent.
 */
public record UpdateStockQuantityRequest(
        @NotNull @Min(-MAX_QUANTITY_CHANGE) @Max(MAX_QUANTITY_CHANGE) Integer quantityChange) {

    public static final int MAX_QUANTITY_CHANGE = 1_000_000;

    @AssertTrue(message = "must not be zero")
    public boolean isQuantityChangeNonZero() {
        return quantityChange == null || quantityChange != 0;
    }
}
