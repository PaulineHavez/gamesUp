package com.gamesup.command;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Component;

import com.gamesup.command.dto.CommandLineResponse;
import com.gamesup.command.dto.CommandResponse;
import com.gamesup.user.User;

@Component
public class CommandMapper {

    /** A new command starts unpaid, undelivered and not archived; lines are added with Command#newLine. */
    public Command toEntity(User user) {
        return new Command(null, false, false, false, user, null, null);
    }

    /**
     * Reads the lazy lines: call it inside a transaction.
     * In a page, the lines are loaded in batches (default_batch_fetch_size), not one query each.
     */
    public CommandResponse toResponse(Command command) {
        List<CommandLineResponse> lines = command.getLines().stream()
                .map(this::toLineResponse)
                .toList();
        BigDecimal total = lines.stream()
                .map(CommandLineResponse::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CommandResponse(
                command.getId(),
                command.getUser().getId(),
                command.isPaid(),
                command.isDelivered(),
                command.isArchived(),
                lines,
                total,
                command.getCreatedAt(),
                command.getUpdatedAt());
    }

    /** Only reads the edition id: no extra query. */
    public CommandLineResponse toLineResponse(CommandLine line) {
        return new CommandLineResponse(
                line.getId(),
                line.getEdition().getId(),
                line.getQuantity(),
                line.getUnitPrice(),
                line.getTotal(),
                line.getCreatedAt(),
                line.getUpdatedAt());
    }
}
