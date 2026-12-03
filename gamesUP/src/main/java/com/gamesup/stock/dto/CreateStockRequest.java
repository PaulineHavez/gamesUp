package com.gamesup.stock.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * The edition is given by the URL (/api/editions/{editionId}/stock).
 */
public record CreateStockRequest(
        @NotNull @PositiveOrZero Integer quantity) {
}
