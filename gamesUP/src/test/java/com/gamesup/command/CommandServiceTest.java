package com.gamesup.command;

import static com.gamesup.common.TestDataFactory.COMMAND_ID;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.LINE_ID;
import static com.gamesup.common.TestDataFactory.OTHER_EDITION_ID;
import static com.gamesup.common.TestDataFactory.OTHER_EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.OTHER_USER_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createDeliveredCommand;
import static com.gamesup.common.TestDataFactory.createEdition;
import static com.gamesup.common.TestDataFactory.createOtherEdition;
import static com.gamesup.common.TestDataFactory.createPaidCommand;
import static com.gamesup.common.TestDataFactory.createUnpaidCommand;
import static com.gamesup.common.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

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
import com.gamesup.game.EditionService;
import com.gamesup.game.exception.EditionNotFoundException;
import com.gamesup.stock.StockService;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.user.UserService;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class CommandServiceTest {

    private static final String OTHER_LINE_ID = "line-2";

    @Mock
    private CommandRepository commandRepository;

    @Mock
    private UserService userService;

    @Mock
    private EditionService editionService;

    @Mock
    private StockService stockService;

    // Real mapper: it has no dependency, so the tests also check the actual mapping and totals
    private final CommandMapper commandMapper = new CommandMapper();

    private CommandService commandService;

    @BeforeEach
    void setUp() {
        commandService = new CommandService(commandRepository, commandMapper, userService, editionService,
                stockService);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveUnpaidCommandWithLines_whenUserAndEditionsExist() {
        // Arrange
        CreateCommandRequest request = new CreateCommandRequest(List.of(
                new CommandLineRequest(EDITION_ID, 2),
                new CommandLineRequest(OTHER_EDITION_ID, 1)));
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(createEdition());
        when(editionService.findEditionOrThrow(OTHER_EDITION_ID))
                .thenReturn(createOtherEdition());
        when(commandRepository.saveAndFlush(any(Command.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        CommandResponse result = commandService.create(USER_ID, request);

        // Assert
        ArgumentCaptor<Command> savedCommand = ArgumentCaptor.forClass(Command.class);
        verify(commandRepository).saveAndFlush(savedCommand.capture());
        assertThat(savedCommand.getValue().getLines()).hasSize(2);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.paid()).isFalse();
        assertThat(result.delivered()).isFalse();
        assertThat(result.archived()).isFalse();
        assertThat(result.lines()).extracting(CommandLineResponse::editionId)
                .containsExactly(EDITION_ID, OTHER_EDITION_ID);
        // Unit price is copied from the edition price
        assertThat(result.lines()).extracting(CommandLineResponse::unitPrice)
                .containsExactly(EDITION_PRICE, OTHER_EDITION_PRICE);
        // 2 x 39.90 + 1 x 15.00
        assertThat(result.total()).isEqualByComparingTo("94.80");
    }

    @Test
    void create_shouldNotTouchStock_whenCommandIsCreated() {
        // Arrange
        CreateCommandRequest request = new CreateCommandRequest(
                List.of(new CommandLineRequest(EDITION_ID, 2)));
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(createEdition());
        when(commandRepository.saveAndFlush(any(Command.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        commandService.create(USER_ID, request);

        // Assert
        // The stock is only reserved when the command is paid
        verifyNoInteractions(stockService);
    }

    @Test
    void create_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        CreateCommandRequest request = new CreateCommandRequest(
                List.of(new CommandLineRequest(EDITION_ID, 2)));
        when(userService.findUserOrThrow(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandService.create(USER_ID, request))
                .isInstanceOf(UserNotFoundException.class);
        verifyNoInteractions(editionService);
        verify(commandRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        CreateCommandRequest request = new CreateCommandRequest(
                List.of(new CommandLineRequest(EDITION_ID, 2)));
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(editionService.findEditionOrThrow(EDITION_ID)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandService.create(USER_ID, request))
                .isInstanceOf(EditionNotFoundException.class);
        verify(commandRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnCommandWithLinesAndTotal_whenCommandExists() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.getById(COMMAND_ID);

        // Assert
        assertThat(result.id()).isEqualTo(COMMAND_ID);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.lines()).extracting(CommandLineResponse::id).containsExactly(LINE_ID);
        assertThat(result.total()).isEqualByComparingTo("79.80");
        assertThat(result.createdAt()).isEqualTo(FIXED_DATE);
    }

    @Test
    void getById_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.getById(COMMAND_ID))
                .isInstanceOf(CommandNotFoundException.class)
                .hasMessageContaining(COMMAND_ID);
    }

    // ---------- getByIdForUser ----------

    @Test
    void getByIdForUser_shouldReturnCommand_whenCommandBelongsToUser() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(createUnpaidCommand()));

        // Act
        CommandResponse result = commandService.getByIdForUser(USER_ID, COMMAND_ID);

        // Assert
        assertThat(result.id()).isEqualTo(COMMAND_ID);
        assertThat(result.userId()).isEqualTo(USER_ID);
        assertThat(result.lines()).extracting(CommandLineResponse::id).containsExactly(LINE_ID);
    }

    @Test
    void getByIdForUser_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange: the command of USER_ID is not found for OTHER_USER_ID
        when(commandRepository.findByIdAndUserId(COMMAND_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.getByIdForUser(OTHER_USER_ID, COMMAND_ID))
                .isInstanceOf(CommandNotFoundException.class)
                .hasMessageContaining(COMMAND_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(commandRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(createUnpaidCommand()), pageable, 1));

        // Act
        Page<CommandResponse> result = commandService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(CommandResponse::id).containsExactly(COMMAND_ID);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoCommand() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(commandRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<CommandResponse> result = commandService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- getByUser ----------

    @Test
    void getByUser_shouldReturnCommandsOfUser_whenUserExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenReturn(createUser());
        when(commandRepository.findByUserId(USER_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(createUnpaidCommand()), pageable, 1));

        // Act
        Page<CommandResponse> result = commandService.getByUser(USER_ID, pageable);

        // Assert
        assertThat(result.getContent()).extracting(CommandResponse::userId).containsExactly(USER_ID);
    }

    @Test
    void getByUser_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userService.findUserOrThrow(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandService.getByUser(USER_ID, pageable))
                .isInstanceOf(UserNotFoundException.class);
        verify(commandRepository, never()).findByUserId(anyString(), any(Pageable.class));
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_shouldRemoveStockAndMarkAsPaid_whenPaymentIsRequested() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(true, null, null));

        // Assert
        verify(stockService).removePurchasedQuantities(Map.of(EDITION_ID, 2));
        assertThat(result.paid()).isTrue();
        assertThat(result.delivered()).isFalse();
    }

    @Test
    void updateStatus_shouldSumQuantitiesPerEdition_whenTwoLinesOrderSameEdition() {
        // Arrange
        // The command already has a line of LINE_QUANTITY (2) x EDITION_ID
        Command command = createUnpaidCommand();
        command.newLine(createEdition(), 3);
        command.newLine(createOtherEdition(), 1);
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        commandService.updateStatus(COMMAND_ID, new UpdateCommandStatusRequest(true, null, null));

        // Assert
        verify(stockService).removePurchasedQuantities(Map.of(EDITION_ID, 5, OTHER_EDITION_ID, 1));
    }

    @Test
    void updateStatus_shouldNotRemoveStockTwice_whenCommandIsAlreadyPaid() {
        // Arrange
        Command command = createPaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(true, null, null));

        // Assert
        assertThat(result.paid()).isTrue();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldNotMarkAsPaid_whenStockIsInsufficient() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));
        doThrow(new InsufficientStockException(EDITION_ID, 2, 1))
                .when(stockService).removePurchasedQuantities(anyMap());

        // Act & Assert
        assertThatThrownBy(() -> commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(true, true, true)))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(command.isPaid()).isFalse();
        assertThat(command.isDelivered()).isFalse();
        assertThat(command.isArchived()).isFalse();
    }

    @Test
    void updateStatus_shouldMarkAsDelivered_whenCommandIsPaid() {
        // Arrange
        Command command = createPaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(null, true, null));

        // Assert
        assertThat(result.delivered()).isTrue();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldPayThenDeliver_whenBothAreRequestedTogether() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(true, true, null));

        // Assert
        verify(stockService).removePurchasedQuantities(Map.of(EDITION_ID, 2));
        assertThat(result.paid()).isTrue();
        assertThat(result.delivered()).isTrue();
    }

    @Test
    void updateStatus_shouldThrowException_whenDeliveryIsRequestedForUnpaidCommand() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act & Assert
        assertThatThrownBy(() -> commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(null, true, null)))
                .isInstanceOf(CommandNotPaidException.class)
                .hasMessageContaining(COMMAND_ID);
        assertThat(command.isDelivered()).isFalse();
    }

    @Test
    void updateStatus_shouldIgnoreDelivery_whenCommandIsAlreadyDelivered() {
        // Arrange
        Command command = createDeliveredCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(null, true, null));

        // Assert
        assertThat(result.delivered()).isTrue();
    }

    @Test
    void updateStatus_shouldArchiveCommand_whenArchivingIsRequested() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(null, null, true));

        // Assert
        assertThat(result.archived()).isTrue();
        assertThat(result.paid()).isFalse();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldChangeNothing_whenAllFieldsAreNull() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.of(command));

        // Act
        CommandResponse result = commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(null, null, null));

        // Assert
        assertThat(result.paid()).isFalse();
        assertThat(result.delivered()).isFalse();
        assertThat(result.archived()).isFalse();
        verifyNoInteractions(stockService);
    }

    @Test
    void updateStatus_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandRepository.findById(COMMAND_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.updateStatus(COMMAND_ID,
                new UpdateCommandStatusRequest(true, null, null)))
                .isInstanceOf(CommandNotFoundException.class);
        verifyNoInteractions(stockService);
    }

    // ---------- getLine ----------

    @Test
    void getLine_shouldReturnLine_whenLineBelongsToCommand() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(createUnpaidCommand()));

        // Act
        CommandLineResponse result = commandService.getLine(USER_ID, COMMAND_ID, LINE_ID);

        // Assert
        assertThat(result.id()).isEqualTo(LINE_ID);
        assertThat(result.editionId()).isEqualTo(EDITION_ID);
        assertThat(result.quantity()).isEqualTo(2);
        assertThat(result.unitPrice()).isEqualByComparingTo(EDITION_PRICE);
        assertThat(result.total()).isEqualByComparingTo("79.80");
    }

    @Test
    void getLine_shouldThrowException_whenLineIsNotInCommand() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(createUnpaidCommand()));

        // Act & Assert
        assertThatThrownBy(() -> commandService.getLine(USER_ID, COMMAND_ID, "unknown-line"))
                .isInstanceOf(CommandLineNotFoundException.class)
                .hasMessageContaining("unknown-line")
                .hasMessageContaining(COMMAND_ID);
    }

    @Test
    void getLine_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.getLine(USER_ID, COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandNotFoundException.class);
    }

    @Test
    void getLine_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange: the command of USER_ID is not found for OTHER_USER_ID
        when(commandRepository.findByIdAndUserId(COMMAND_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.getLine(OTHER_USER_ID, COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandNotFoundException.class)
                .hasMessageContaining(COMMAND_ID);
    }

    // ---------- addLine ----------

    @Test
    void addLine_shouldAddLineWithEditionPrice_whenCommandIsNotPaid() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));
        when(editionService.findEditionOrThrow(OTHER_EDITION_ID))
                .thenReturn(createOtherEdition());

        // Act
        CommandLineResponse result = commandService.addLine(USER_ID, COMMAND_ID,
                new CommandLineRequest(OTHER_EDITION_ID, 3));

        // Assert
        assertThat(command.getLines()).hasSize(2);
        assertThat(result.editionId()).isEqualTo(OTHER_EDITION_ID);
        assertThat(result.quantity()).isEqualTo(3);
        assertThat(result.unitPrice()).isEqualByComparingTo(OTHER_EDITION_PRICE);
        assertThat(result.total()).isEqualByComparingTo("45.00");
    }

    @Test
    void addLine_shouldThrowException_whenCommandIsPaid() {
        // Arrange
        Command command = createPaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act & Assert
        assertThatThrownBy(() -> commandService.addLine(USER_ID, COMMAND_ID, new CommandLineRequest(OTHER_EDITION_ID, 3)))
                .isInstanceOf(CommandAlreadyPaidException.class)
                .hasMessageContaining(COMMAND_ID);
        assertThat(command.getLines()).hasSize(1);
        verifyNoInteractions(editionService);
    }

    @Test
    void addLine_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));
        when(editionService.findEditionOrThrow(OTHER_EDITION_ID))
                .thenThrow(new EditionNotFoundException(OTHER_EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandService.addLine(USER_ID, COMMAND_ID, new CommandLineRequest(OTHER_EDITION_ID, 3)))
                .isInstanceOf(EditionNotFoundException.class);
        assertThat(command.getLines()).hasSize(1);
    }

    @Test
    void addLine_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.addLine(USER_ID, COMMAND_ID, new CommandLineRequest(EDITION_ID, 1)))
                .isInstanceOf(CommandNotFoundException.class);
        verifyNoInteractions(editionService);
    }

    @Test
    void addLine_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange: the command of USER_ID is not found for OTHER_USER_ID
        when(commandRepository.findByIdAndUserId(COMMAND_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.addLine(OTHER_USER_ID, COMMAND_ID,
                new CommandLineRequest(EDITION_ID, 1)))
                .isInstanceOf(CommandNotFoundException.class);
        verifyNoInteractions(editionService);
    }

    // ---------- changeLineQuantity ----------

    @Test
    void changeLineQuantity_shouldUpdateQuantityAndTotal_whenCommandIsNotPaid() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act
        CommandLineResponse result = commandService.changeLineQuantity(USER_ID, COMMAND_ID, LINE_ID,
                new UpdateCommandLineRequest(5));

        // Assert
        assertThat(result.quantity()).isEqualTo(5);
        // The unit price stays frozen, only the total follows the quantity
        assertThat(result.unitPrice()).isEqualByComparingTo(EDITION_PRICE);
        assertThat(result.total()).isEqualByComparingTo("199.50");
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenCommandIsPaid() {
        // Arrange
        Command command = createPaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act & Assert
        assertThatThrownBy(() -> commandService.changeLineQuantity(USER_ID, COMMAND_ID, LINE_ID,
                new UpdateCommandLineRequest(5)))
                .isInstanceOf(CommandAlreadyPaidException.class);
        assertThat(command.getLines().get(0).getQuantity()).isEqualTo(2);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenLineIsNotInCommand() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(createUnpaidCommand()));

        // Act & Assert
        assertThatThrownBy(() -> commandService.changeLineQuantity(USER_ID, COMMAND_ID, "unknown-line",
                new UpdateCommandLineRequest(5)))
                .isInstanceOf(CommandLineNotFoundException.class);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.changeLineQuantity(USER_ID, COMMAND_ID, LINE_ID,
                new UpdateCommandLineRequest(5)))
                .isInstanceOf(CommandNotFoundException.class);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange: the command of USER_ID is not found for OTHER_USER_ID
        when(commandRepository.findByIdAndUserId(COMMAND_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.changeLineQuantity(OTHER_USER_ID, COMMAND_ID, LINE_ID,
                new UpdateCommandLineRequest(5)))
                .isInstanceOf(CommandNotFoundException.class);
    }

    // ---------- removeLine ----------

    @Test
    void removeLine_shouldRemoveLine_whenCommandHasOtherLines() {
        // Arrange
        Command command = createUnpaidCommand();
        CommandLine otherLine = command.newLine(createOtherEdition(), 1);
        ReflectionTestUtils.setField(otherLine, "id", OTHER_LINE_ID);
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act
        commandService.removeLine(USER_ID, COMMAND_ID, LINE_ID);

        // Assert
        assertThat(command.getLines()).extracting(CommandLine::getId).containsExactly(OTHER_LINE_ID);
    }

    @Test
    void removeLine_shouldThrowException_whenItIsTheLastLine() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act & Assert
        assertThatThrownBy(() -> commandService.removeLine(USER_ID, COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandMustHaveLinesException.class)
                .hasMessageContaining(COMMAND_ID);
        assertThat(command.getLines()).hasSize(1);
    }

    @Test
    void removeLine_shouldThrowException_whenCommandIsPaid() {
        // Arrange
        Command command = createPaidCommand();
        CommandLine otherLine = command.newLine(createOtherEdition(), 1);
        ReflectionTestUtils.setField(otherLine, "id", OTHER_LINE_ID);
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act & Assert
        assertThatThrownBy(() -> commandService.removeLine(USER_ID, COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandAlreadyPaidException.class);
        assertThat(command.getLines()).hasSize(2);
    }

    @Test
    void removeLine_shouldThrowException_whenLineIsNotInCommand() {
        // Arrange
        Command command = createUnpaidCommand();
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.of(command));

        // Act & Assert
        assertThatThrownBy(() -> commandService.removeLine(USER_ID, COMMAND_ID, "unknown-line"))
                .isInstanceOf(CommandLineNotFoundException.class);
        assertThat(command.getLines()).hasSize(1);
    }

    @Test
    void removeLine_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandRepository.findByIdAndUserId(COMMAND_ID, USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.removeLine(USER_ID, COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandNotFoundException.class);
    }

    @Test
    void removeLine_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange: the command of USER_ID is not found for OTHER_USER_ID
        when(commandRepository.findByIdAndUserId(COMMAND_ID, OTHER_USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> commandService.removeLine(OTHER_USER_ID, COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandNotFoundException.class);
    }
}
