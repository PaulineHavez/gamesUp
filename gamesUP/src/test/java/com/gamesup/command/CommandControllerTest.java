package com.gamesup.command;

import static com.gamesup.common.TestDataFactory.COMMAND_ID;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.LINE_ID;
import static com.gamesup.common.TestDataFactory.LINE_QUANTITY;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.gamesup.command.dto.CommandLineResponse;
import com.gamesup.command.dto.CommandResponse;
import com.gamesup.command.dto.UpdateCommandStatusRequest;
import com.gamesup.command.exception.CommandNotFoundException;
import com.gamesup.command.exception.CommandNotPaidException;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class CommandControllerTest {

    private static final BigDecimal LINE_TOTAL = EDITION_PRICE.multiply(BigDecimal.valueOf(LINE_QUANTITY));
    private static final CommandResponse COMMAND_RESPONSE = new CommandResponse(COMMAND_ID, USER_ID, false, false,
            false, List.of(new CommandLineResponse(LINE_ID, EDITION_ID, LINE_QUANTITY, EDITION_PRICE, LINE_TOTAL,
                    FIXED_DATE, FIXED_DATE)),
            LINE_TOTAL, FIXED_DATE, FIXED_DATE);

    @Mock
    private CommandService commandService;

    @InjectMocks
    private CommandController commandController;

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithCommand_whenCommandExists() {
        // Arrange
        when(commandService.getById(COMMAND_ID)).thenReturn(COMMAND_RESPONSE);

        // Act
        ResponseEntity<CommandResponse> response = commandController.getById(COMMAND_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(COMMAND_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenCommandDoesNotExist() {
        // Arrange
        when(commandService.getById(COMMAND_ID)).thenThrow(new CommandNotFoundException(COMMAND_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandController.getById(COMMAND_ID))
                .isInstanceOf(CommandNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<CommandResponse> page = new PageImpl<>(List.of(COMMAND_RESPONSE), pageable, 1);
        when(commandService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<CommandResponse>> response = commandController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- getByUser ----------

    @Test
    void getByUser_shouldReturn200WithPage_whenUserExists() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<CommandResponse> page = new PageImpl<>(List.of(COMMAND_RESPONSE), pageable, 1);
        when(commandService.getByUser(USER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<CommandResponse>> response = commandController.getByUser(USER_ID, pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    @Test
    void getByUser_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(commandService.getByUser(USER_ID, pageable)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandController.getByUser(USER_ID, pageable))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_shouldReturn200WithCommand_whenPaymentIsRequested() {
        // Arrange
        UpdateCommandStatusRequest request = new UpdateCommandStatusRequest(true, null, null);
        when(commandService.updateStatus(COMMAND_ID, request)).thenReturn(COMMAND_RESPONSE);

        // Act
        ResponseEntity<CommandResponse> response = commandController.updateStatus(COMMAND_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(COMMAND_RESPONSE);
    }

    @Test
    void updateStatus_shouldThrowException_whenStockIsInsufficient() {
        // Arrange
        UpdateCommandStatusRequest request = new UpdateCommandStatusRequest(true, null, null);
        when(commandService.updateStatus(COMMAND_ID, request))
                .thenThrow(new InsufficientStockException(EDITION_ID, LINE_QUANTITY, 0));

        // Act & Assert
        assertThatThrownBy(() -> commandController.updateStatus(COMMAND_ID, request))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void updateStatus_shouldThrowException_whenDeliveryIsRequestedForUnpaidCommand() {
        // Arrange
        UpdateCommandStatusRequest request = new UpdateCommandStatusRequest(null, true, null);
        when(commandService.updateStatus(COMMAND_ID, request)).thenThrow(new CommandNotPaidException(COMMAND_ID));

        // Act & Assert
        assertThatThrownBy(() -> commandController.updateStatus(COMMAND_ID, request))
                .isInstanceOf(CommandNotPaidException.class);
    }
}
