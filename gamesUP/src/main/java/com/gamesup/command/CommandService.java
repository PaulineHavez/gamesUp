package com.gamesup.command;

import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.command.dto.CommandLineRequest;
import com.gamesup.command.dto.CommandLineResponse;
import com.gamesup.command.dto.CommandResponse;
import com.gamesup.command.dto.CreateCommandRequest;
import com.gamesup.command.dto.UpdateCommandLineRequest;
import com.gamesup.command.dto.UpdateCommandStatusRequest;
import com.gamesup.command.exception.CommandAlreadyPaidException;
import com.gamesup.command.exception.CommandLineNotFoundException;
import com.gamesup.command.exception.CommandMustHaveLinesException;
import com.gamesup.command.exception.CommandNotFoundException;
import com.gamesup.command.exception.CommandNotPaidException;
import com.gamesup.game.Edition;
import com.gamesup.game.EditionService;
import com.gamesup.stock.StockService;
import com.gamesup.user.User;
import com.gamesup.user.UserService;

/**
 * Commands and their lines (a composition: lines have no service of their own).
 * Commands are never deleted: the order history is kept, use archived instead.
 *
 * <p>A user creates and changes only their own commands: the methods that take a userId
 * look the command up with it, so the command of another user is "not found".
 *
 * <p>A loaded command is managed: changes are written by flush(). save() is only used for a
 * new command, because merging a managed command would copy its new lines instead of
 * persisting them, and the response would show lines without id.
 */
@Service
public class CommandService {

    private final CommandRepository commandRepository;
    private final CommandMapper commandMapper;
    private final UserService userService;
    private final EditionService editionService;
    private final StockService stockService;

    public CommandService(CommandRepository commandRepository, CommandMapper commandMapper,
            UserService userService, EditionService editionService, StockService stockService) {
        this.commandRepository = commandRepository;
        this.commandMapper = commandMapper;
        this.userService = userService;
        this.editionService = editionService;
        this.stockService = stockService;
    }

    /** Creates a command for the user; the stock is not touched here, it is only reserved when the command is paid. */
    @Transactional
    public CommandResponse create(String userId, CreateCommandRequest request) {
        User user = userService.findUserOrThrow(userId);
        Command command = commandMapper.toEntity(user);
        for (CommandLineRequest lineRequest : request.lines()) {
            addLine(command, lineRequest);
        }
        // Flush now so that ids and timestamps of the command and its lines are in the response
        return commandMapper.toResponse(commandRepository.saveAndFlush(command));
    }

    @Transactional(readOnly = true)
    public CommandResponse getById(String id) {
        return commandMapper.toResponse(findCommandOrThrow(id));
    }

    /**
     * Returns a command of the user.
     *
     * @throws CommandNotFoundException if the command does not exist or belongs to another user
     */
    @Transactional(readOnly = true)
    public CommandResponse getByIdForUser(String userId, String commandId) {
        return commandMapper.toResponse(findOwnedCommandOrThrow(userId, commandId));
    }

    @Transactional(readOnly = true)
    public Page<CommandResponse> getAll(Pageable pageable) {
        return commandRepository.findAll(pageable).map(commandMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<CommandResponse> getByUser(String userId, Pageable pageable) {
        userService.findUserOrThrow(userId);
        return commandRepository.findByUserId(userId, pageable).map(commandMapper::toResponse);
    }

    /**
     * Applies the requested steps in order: payment, delivery, archiving.
     * Each step already done is ignored, so a repeated request never removes stock twice.
     *
     * @throws com.gamesup.stock.exception.InsufficientStockException if the stock cannot cover
     *         the payment; nothing is changed then
     * @throws CommandNotPaidException if delivery is requested for an unpaid command
     */
    @Transactional
    public CommandResponse updateStatus(String id, UpdateCommandStatusRequest request) {
        Command command = findCommandOrThrow(id);
        if (Boolean.TRUE.equals(request.paid()) && !command.isPaid()) {
            pay(command);
        }
        if (Boolean.TRUE.equals(request.delivered()) && !command.isDelivered()) {
            deliver(command);
        }
        if (Boolean.TRUE.equals(request.archived())) {
            command.archive();
        }
        commandRepository.flush();
        return commandMapper.toResponse(command);
    }

    /**
     * Returns a line of a command of the user.
     *
     * @throws CommandNotFoundException if the command does not exist or belongs to another user
     */
    @Transactional(readOnly = true)
    public CommandLineResponse getLine(String userId, String commandId, String lineId) {
        Command command = findOwnedCommandOrThrow(userId, commandId);
        return commandMapper.toLineResponse(findLineOrThrow(command, lineId));
    }

    /**
     * Adds a line to a command of the user.
     *
     * @throws CommandNotFoundException if the command does not exist or belongs to another user
     * @throws CommandAlreadyPaidException if the command has been paid
     */
    @Transactional
    public CommandLineResponse addLine(String userId, String commandId, CommandLineRequest request) {
        Command command = findOwnedCommandOrThrow(userId, commandId);
        ensureNotPaid(command);
        CommandLine line = addLine(command, request);
        // The new line is persisted by cascade at flush: its id is then set
        commandRepository.flush();
        return commandMapper.toLineResponse(line);
    }

    /**
     * Changes the quantity of a line of a command of the user.
     *
     * @throws CommandNotFoundException if the command does not exist or belongs to another user
     * @throws CommandAlreadyPaidException if the command has been paid
     */
    @Transactional
    public CommandLineResponse changeLineQuantity(String userId, String commandId, String lineId,
            UpdateCommandLineRequest request) {
        Command command = findOwnedCommandOrThrow(userId, commandId);
        ensureNotPaid(command);
        CommandLine line = findLineOrThrow(command, lineId);
        line.changeQuantity(request.quantity());
        commandRepository.flush();
        return commandMapper.toLineResponse(line);
    }

    /**
     * Removes a line from a command of the user; the line is deleted by orphanRemoval at flush.
     *
     * @throws CommandNotFoundException if the command does not exist or belongs to another user
     * @throws CommandAlreadyPaidException if the command has been paid
     * @throws CommandMustHaveLinesException if it is the last line of the command
     */
    @Transactional
    public void removeLine(String userId, String commandId, String lineId) {
        Command command = findOwnedCommandOrThrow(userId, commandId);
        ensureNotPaid(command);
        CommandLine line = findLineOrThrow(command, lineId);
        if (command.getLines().size() == 1) {
            throw new CommandMustHaveLinesException(commandId);
        }
        command.removeLine(line);
    }

    private CommandLine addLine(Command command, CommandLineRequest request) {
        Edition edition = editionService.findEditionOrThrow(request.editionId());
        return command.newLine(edition, request.quantity());
    }

    /** Removes the ordered items from the stocks (all or nothing), then marks the command paid. */
    private void pay(Command command) {
        stockService.removePurchasedQuantities(sumQuantitiesByEdition(command));
        command.markAsPaid();
    }

    private void deliver(Command command) {
        if (!command.isPaid()) {
            throw new CommandNotPaidException(command.getId());
        }
        command.markAsDelivered();
    }

    /** Two lines may order the same edition: their quantities are added up. */
    private Map<String, Integer> sumQuantitiesByEdition(Command command) {
        return command.getLines().stream()
                .collect(Collectors.groupingBy(
                        line -> line.getEdition().getId(),
                        Collectors.summingInt(CommandLine::getQuantity)));
    }

    private void ensureNotPaid(Command command) {
        if (command.isPaid()) {
            throw new CommandAlreadyPaidException(command.getId());
        }
    }

    private CommandLine findLineOrThrow(Command command, String lineId) {
        return command.getLines().stream()
                .filter(line -> lineId.equals(line.getId()))
                .findFirst()
                .orElseThrow(() -> new CommandLineNotFoundException(command.getId(), lineId));
    }

    private Command findCommandOrThrow(String id) {
        return commandRepository.findById(id)
                .orElseThrow(() -> new CommandNotFoundException(id));
    }

    /** Loads the command only if it belongs to the user. */
    private Command findOwnedCommandOrThrow(String userId, String commandId) {
        return commandRepository.findByIdAndUserId(commandId, userId)
                // Throw "not found" rather than "forbidden": do not reveal that the command exists
                .orElseThrow(() -> new CommandNotFoundException(commandId));
    }
}
