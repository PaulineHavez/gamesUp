package com.gamesup.purchase.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * total is the sum of the line totals.
 */
public record PurchaseResponse(
        String id,
        String userId,
        boolean paid,
        boolean delivered,
        boolean archived,
        List<PurchaseLineResponse> lines,
        BigDecimal total,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
