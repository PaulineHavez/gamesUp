package com.gamesup.purchase.dto;

import jakarta.validation.constraints.AssertTrue;

/**
 * Moves a purchase forward: each field can only be set to true (null = unchanged),
 * because a payment, a delivery or an archiving cannot be undone.
 */
public record UpdatePurchaseStatusRequest(
        @AssertTrue(message = "can only be set to true") Boolean paid,
        @AssertTrue(message = "can only be set to true") Boolean delivered,
        @AssertTrue(message = "can only be set to true") Boolean archived) {
}
