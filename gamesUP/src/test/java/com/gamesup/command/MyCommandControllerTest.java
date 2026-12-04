package com.gamesup.command;

import static com.gamesup.common.TestDataFactory.COMMAND_ID;
import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.EDITION_PRICE;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.LINE_ID;
import static com.gamesup.common.TestDataFactory.LINE_QUANTITY;
import static com.gamesup.common.TestDataFactory.OTHER_USER_ID;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.createJwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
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

import com.gamesup.command.dto.CommandLineRequest;
import com.gamesup.command.dto.CommandLineResponse;
import com.gamesup.command.dto.CommandResponse;
import com.gamesup.command.dto.CreateCommandRequest;
import com.gamesup.command.dto.UpdateCommandLineRequest;
import com.gamesup.command.exception.CommandAlreadyPaidException;
import com.gamesup.command.exception.CommandLineNotFoundException;
import com.gamesup.command.exception.CommandMustHaveLinesException;
import com.gamesup.command.exception.CommandNotFoundException;
import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.game.exception.EditionNotFoundException;

@ExtendWith(MockitoExtension.class)
class MyCommandControllerTest {

    private static final BigDecimal LINE_TOTAL = EDITION_PRICE.multiply(BigDecimal.valueOf(LINE_QUANTITY));
    private static final CommandLineResponse LINE_RESPONSE = new CommandLineResponse(LINE_ID, EDITION_ID,
            LINE_QUANTITY, EDITION_PRICE, LINE_TOTAL, FIXED_DATE, FIXED_DATE);
    private static final CommandResponse COMMAND_RESPONSE = new CommandResponse(COMMAND_ID, USER_ID, false, false,
            false, List.of(LINE_RESPONSE), LINE_TOTAL, FIXED_DATE, FIXED_DATE);
    private static final CommandLineRequest LINE_REQUEST = new CommandLineRequest(EDITION_ID, LINE_QUANTITY);

    @Mock
    private CommandService commandService;

    @InjectMocks
    private MyCommandController myCommandController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldCreateCommandForTokenUserAndReturn201_whenEditionsExist() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/me/commands");
        CreateCommandRequest request = new CreateCommandRequest(List.of(LINE_REQUEST));
        when(commandService.create(USER_ID, request)).thenReturn(COMMAND_RESPONSE);

        // Act
        ResponseEntity<CommandResponse> response = myCommandController.create(createJwt(USER_ID), request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/me/commands/" + COMMAND_ID));
        assertThat(response.getBody()).isEqualTo(COMMAND_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        CreateCommandRequest request = new CreateCommandRequest(List.of(LINE_REQUEST));
        when(commandService.create(USER_ID, request)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.create(createJwt(USER_ID), request))
                .isInstanceOf(EditionNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithCommandsOfTokenUser() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<CommandResponse> page = new PageImpl<>(List.of(COMMAND_RESPONSE), pageable, 1);
        when(commandService.getByUser(USER_ID, pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<CommandResponse>> response = myCommandController.getAll(createJwt(USER_ID), pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithCommand_whenCommandBelongsToTokenUser() {
        // Arrange
        when(commandService.getByIdForUser(USER_ID, COMMAND_ID)).thenReturn(COMMAND_RESPONSE);

        // Act
        ResponseEntity<CommandResponse> response = myCommandController.getById(createJwt(USER_ID), COMMAND_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(COMMAND_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange
        when(commandService.getByIdForUser(OTHER_USER_ID, COMMAND_ID))
                .thenThrow(new CommandNotFoundException(COMMAND_ID));

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.getById(createJwt(OTHER_USER_ID), COMMAND_ID))
                .isInstanceOf(CommandNotFoundException.class);
    }

    // ---------- addLine ----------

    @Test
    void addLine_shouldReturn201WithLineLocation_whenServiceAddsLine() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/me/commands/" + COMMAND_ID + "/lines");
        when(commandService.addLine(USER_ID, COMMAND_ID, LINE_REQUEST)).thenReturn(LINE_RESPONSE);

        // Act
        ResponseEntity<CommandLineResponse> response =
                myCommandController.addLine(createJwt(USER_ID), COMMAND_ID, LINE_REQUEST);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/me/commands/" + COMMAND_ID + "/lines/" + LINE_ID));
        assertThat(response.getBody()).isEqualTo(LINE_RESPONSE);
    }

    @Test
    void addLine_shouldPropagateException_whenServiceRejectsPaidCommand() {
        // Arrange
        when(commandService.addLine(USER_ID, COMMAND_ID, LINE_REQUEST))
                .thenThrow(new CommandAlreadyPaidException(COMMAND_ID));

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.addLine(createJwt(USER_ID), COMMAND_ID, LINE_REQUEST))
                .isInstanceOf(CommandAlreadyPaidException.class);
    }

    @Test
    void addLine_shouldThrowException_whenCommandBelongsToAnotherUser() {
        // Arrange
        when(commandService.addLine(OTHER_USER_ID, COMMAND_ID, LINE_REQUEST))
                .thenThrow(new CommandNotFoundException(COMMAND_ID));

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.addLine(createJwt(OTHER_USER_ID), COMMAND_ID, LINE_REQUEST))
                .isInstanceOf(CommandNotFoundException.class);
    }

    // ---------- getLine ----------

    @Test
    void getLine_shouldReturn200WithLine_whenCommandBelongsToTokenUser() {
        // Arrange
        when(commandService.getLine(USER_ID, COMMAND_ID, LINE_ID)).thenReturn(LINE_RESPONSE);

        // Act
        ResponseEntity<CommandLineResponse> response =
                myCommandController.getLine(createJwt(USER_ID), COMMAND_ID, LINE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(LINE_RESPONSE);
    }

    @Test
    void getLine_shouldThrowException_whenLineIsNotInCommand() {
        // Arrange
        when(commandService.getLine(USER_ID, COMMAND_ID, "unknown-line"))
                .thenThrow(new CommandLineNotFoundException(COMMAND_ID, "unknown-line"));

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.getLine(createJwt(USER_ID), COMMAND_ID, "unknown-line"))
                .isInstanceOf(CommandLineNotFoundException.class);
    }

    // ---------- changeLineQuantity ----------

    @Test
    void changeLineQuantity_shouldReturn200WithLine_whenCommandIsNotPaid() {
        // Arrange
        UpdateCommandLineRequest request = new UpdateCommandLineRequest(5);
        when(commandService.changeLineQuantity(USER_ID, COMMAND_ID, LINE_ID, request)).thenReturn(LINE_RESPONSE);

        // Act
        ResponseEntity<CommandLineResponse> response =
                myCommandController.changeLineQuantity(createJwt(USER_ID), COMMAND_ID, LINE_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(LINE_RESPONSE);
    }

    @Test
    void changeLineQuantity_shouldThrowException_whenCommandIsPaid() {
        // Arrange
        UpdateCommandLineRequest request = new UpdateCommandLineRequest(5);
        when(commandService.changeLineQuantity(USER_ID, COMMAND_ID, LINE_ID, request))
                .thenThrow(new CommandAlreadyPaidException(COMMAND_ID));

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.changeLineQuantity(createJwt(USER_ID), COMMAND_ID, LINE_ID,
                request))
                .isInstanceOf(CommandAlreadyPaidException.class);
    }

    // ---------- removeLine ----------

    @Test
    void removeLine_shouldReturn204_whenCommandHasOtherLines() {
        // Act
        ResponseEntity<Void> response = myCommandController.removeLine(createJwt(USER_ID), COMMAND_ID, LINE_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(commandService).removeLine(USER_ID, COMMAND_ID, LINE_ID);
    }

    @Test
    void removeLine_shouldThrowException_whenItIsTheLastLine() {
        // Arrange
        doThrow(new CommandMustHaveLinesException(COMMAND_ID))
                .when(commandService).removeLine(USER_ID, COMMAND_ID, LINE_ID);

        // Act & Assert
        assertThatThrownBy(() -> myCommandController.removeLine(createJwt(USER_ID), COMMAND_ID, LINE_ID))
                .isInstanceOf(CommandMustHaveLinesException.class);
    }
}
