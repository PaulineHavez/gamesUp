package com.gamesup.game.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.gamesup.game.PriceUnit;

public record EditionResponse(
        String id,
        String language,
        BigDecimal price,
        PriceUnit priceUnit,
        String ean,
        String gameId,
        String publisherId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
