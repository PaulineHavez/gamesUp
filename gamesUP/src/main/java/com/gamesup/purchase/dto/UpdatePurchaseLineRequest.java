package com.gamesup.purchase.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Only the quantity of a line can change: to order another edition, remove the line and add a new one.
 */
public record UpdatePurchaseLineRequest(
        @NotNull @Positive Integer quantity) {
}
