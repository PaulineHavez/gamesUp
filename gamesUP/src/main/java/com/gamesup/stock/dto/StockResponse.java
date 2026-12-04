package com.gamesup.stock.dto;

import java.time.LocalDateTime;

import com.gamesup.stock.StockStatus;

/**
 * editionId is also the stock's id (shared primary key).
 */
public record StockResponse(
        String editionId,
        int quantity,
        StockStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
