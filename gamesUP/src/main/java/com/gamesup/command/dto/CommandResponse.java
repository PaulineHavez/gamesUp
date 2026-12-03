package com.gamesup.command.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * total is the sum of the line totals.
 */
public record CommandResponse(
        String id,
        String userId,
        boolean paid,
        boolean delivered,
        boolean archived,
        List<CommandLineResponse> lines,
        BigDecimal total,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
