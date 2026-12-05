package com.gamesup.purchase.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * unitPrice is the edition price when the line was created; total = unitPrice x quantity.
 */
public record PurchaseLineResponse(
        String id,
        String editionId,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal total,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
