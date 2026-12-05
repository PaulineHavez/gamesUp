package com.gamesup.purchase.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

/** New purchase of the signed-in user: the user comes from the access token, never from the body. */
public record CreatePurchaseRequest(
        @NotEmpty List<@Valid PurchaseLineRequest> lines) {
}
