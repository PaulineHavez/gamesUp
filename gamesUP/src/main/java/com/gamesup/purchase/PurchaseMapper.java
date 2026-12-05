package com.gamesup.purchase;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;

import com.gamesup.purchase.dto.PurchaseLineResponse;
import com.gamesup.purchase.dto.PurchaseResponse;
import com.gamesup.user.User;

@Component
public class PurchaseMapper {

    /** A new purchase starts unpaid, undelivered and not archived; lines are added with Purchase#newLine. */
    public Purchase toEntity(User user) {
        return new Purchase(null, false, false, false, user, null, null);
    }

    /**
     * Reads the lazy lines: call it inside a transaction.
     * In a page, the lines are loaded in batches (default_batch_fetch_size), not one query each.
     */
    public PurchaseResponse toResponse(Purchase purchase) {
        List<PurchaseLineResponse> lines = purchase.getLines().stream()
                .map(this::toLineResponse)
                .toList();
        BigDecimal total = lines.stream()
                .map(PurchaseLineResponse::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PurchaseResponse(
                purchase.getId(),
                purchase.getUser().getId(),
                purchase.isPaid(),
                purchase.isDelivered(),
                purchase.isArchived(),
                lines,
                total,
                purchase.getCreatedAt(),
                purchase.getUpdatedAt());
    }

    /** Only reads the edition id: no extra query. */
    public PurchaseLineResponse toLineResponse(PurchaseLine line) {
        return new PurchaseLineResponse(
                line.getId(),
                line.getEdition().getId(),
                line.getQuantity(),
                line.getUnitPrice(),
                line.getTotal(),
                line.getCreatedAt(),
                line.getUpdatedAt());
    }
}
