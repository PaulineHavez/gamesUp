package com.gamesup.stock.dto;

import java.time.LocalDateTime;

import com.gamesup.stock.InventoryStatus;

/**
 * editionId is also the stock's id (shared primary key).
 */
public record StockResponse(
        String editionId,
        int quantity,
        InventoryStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
