package com.gamesup.purchase.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * One line to order. The unit price is not sent: it is copied from the edition.
 */
public record PurchaseLineRequest(
        @NotBlank String editionId,
        @NotNull @Positive Integer quantity) {
}
