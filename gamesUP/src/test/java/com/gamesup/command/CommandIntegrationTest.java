package com.gamesup.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;
import com.gamesup.game.Edition;
import com.gamesup.stock.StockRepository;
import com.gamesup.user.User;
import com.jayway.jsonpath.JsonPath;

/**
 * Integration tests for the commands: the client manages their own commands under /api/me/commands,
 * the admin sees all commands and changes their status (payment removes the items from the stock).
 * Real controllers, services, security and MySQL container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class CommandIntegrationTest {

    private static final String MY_COMMANDS_URL = "/api/me/commands";
    private static final String MY_COMMAND_URL = "/api/me/commands/{id}";
    private static final String MY_COMMAND_LINES_URL = "/api/me/commands/{commandId}/lines";
    private static final String MY_COMMAND_LINE_URL = "/api/me/commands/{commandId}/lines/{lineId}";
    private static final String COMMAND_URL = "/api/commands/{id}";
    private static final int STOCK_QUANTITY = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private CommandRepository commandRepository;

    @Autowired
    private StockRepository stockRepository;

    private User client;
    private User otherClient;
    private String clientToken;
    private String otherClientToken;
    private String adminToken;
    private Edition edition;

    @BeforeEach
    void setUp() {
        client = dataFactory.createClient();
        clientToken = dataFactory.bearerTokenFor(client);
        otherClient = dataFactory.createOtherClient();
        otherClientToken = dataFactory.bearerTokenFor(otherClient);
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
        edition = dataFactory.createEdition();
    }

    /** Sends a command creation of the client with the given JSON body. */
    private ResultActions performCreate(String body) throws Exception {
        return mockMvc.perform(post(MY_COMMANDS_URL)
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** Sends a status change of the command as admin, with the given JSON body. */
    private ResultActions performUpdateStatusAsAdmin(String commandId, String body) throws Exception {
        return mockMvc.perform(patch(COMMAND_URL, commandId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** Returns the quantity stored in the database for the edition of the test. */
    private int findStoredStockQuantity() {
        return stockRepository.findById(edition.getId()).orElseThrow().getQuantity();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201ForTokenUserWithTotal_whenEditionExists() throws Exception {
        // Act
        ResultActions response = performCreate("""
                {"lines": [{"editionId": "%s", "quantity": 2}]}
                """.formatted(edition.getId()));

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(client.getId()))
                .andExpect(jsonPath("$.paid").value(false))
                .andExpect(jsonPath("$.lines[0].unitPrice").value(39.9))
                .andExpect(jsonPath("$.lines[0].id").isNotEmpty())
                .andExpect(jsonPath("$.total").value(79.8))
                .andReturn();
        String commandId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/me/commands/" + commandId);
        assertThat(commandRepository.findByIdAndUserId(commandId, client.getId())).isPresent();
    }

    @Test
    void create_shouldReturn404_whenEditionDoesNotExist() throws Exception {
        // Act
        ResultActions response = performCreate("""
                {"lines": [{"editionId": "unknown-edition", "quantity": 1}]}
                """);

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void create_shouldReturn400_whenCommandHasNoLine() throws Exception {
        // Act
        ResultActions response = performCreate("""
                {"lines": []}
                """);

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.lines").exists());
    }

    @Test
    void create_shouldReturn400_whenLineQuantityIsZero() throws Exception {
        // Act
        ResultActions response = performCreate("""
                {"lines": [{"editionId": "%s", "quantity": 0}]}
                """.formatted(edition.getId()));

        // Assert: the nested line is validated too
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['lines[0].quantity']").exists());
    }

    @Test
    void create_shouldReturn401_whenTokenIsMissing() throws Exception {
        // Arrange
        long commandCountBefore = commandRepository.count();

        // Act
        ResultActions response = mockMvc.perform(post(MY_COMMANDS_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"lines": [{"editionId": "%s", "quantity": 1}]}
                        """.formatted(edition.getId())));

        // Assert: the request is stopped by security, no command is saved
        response.andExpect(status().isUnauthorized());
        assertThat(commandRepository.count()).isEqualTo(commandCountBefore);
    }

    // ---------- getAll / getById ----------

    @Test
    void getAll_shouldReturnOnlyCommandsOfTokenUser() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);
        dataFactory.createCommand(otherClient, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get(MY_COMMANDS_URL).header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(command.getId())));
    }

    @Test
    void getById_shouldReturn200_whenCommandBelongsToTokenUser() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get(MY_COMMAND_URL, command.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(command.getId()));
    }

    @Test
    void getById_shouldReturn404_whenCommandBelongsToAnotherUser() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act: 404 and not 403, so the other user does not even learn that the command exists
        ResultActions response = mockMvc.perform(get(MY_COMMAND_URL, command.getId())
                .header(HttpHeaders.AUTHORIZATION, otherClientToken));

        // Assert
        response.andExpect(status().isNotFound());
    }

    // ---------- lines ----------

    @Test
    void addLine_shouldReturn201WithLineLocation_whenCommandIsNotPaid() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(post(MY_COMMAND_LINES_URL, command.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"editionId": "%s", "quantity": 3}
                        """.formatted(edition.getId())));

        // Assert
        MvcResult result = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity").value(3))
                .andReturn();
        String lineId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/me/commands/" + command.getId() + "/lines/" + lineId);
        mockMvc.perform(get(MY_COMMAND_URL, command.getId()).header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(jsonPath("$.lines.length()").value(2));
    }

    @Test
    void addLine_shouldReturn409_whenCommandIsPaid() throws Exception {
        // Arrange
        Command command = dataFactory.createPaidCommand(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(post(MY_COMMAND_LINES_URL, command.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"editionId": "%s", "quantity": 1}
                        """.formatted(edition.getId())));

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void getLine_shouldReturn404_whenLineIsNotInCommand() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get(MY_COMMAND_LINE_URL, command.getId(), "unknown-line")
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void changeLineQuantity_shouldReturn200WithNewTotal_whenCommandIsNotPaid() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);
        String lineId = command.getLines().get(0).getId();

        // Act
        ResultActions response = mockMvc.perform(put(MY_COMMAND_LINE_URL, command.getId(), lineId)
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantity": 3}
                        """));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.total").value(119.7));
    }

    @Test
    void changeLineQuantity_shouldReturn404_whenCommandBelongsToAnotherUser() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);
        String lineId = command.getLines().get(0).getId();

        // Act
        ResultActions response = mockMvc.perform(put(MY_COMMAND_LINE_URL, command.getId(), lineId)
                .header(HttpHeaders.AUTHORIZATION, otherClientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantity": 3}
                        """));

        // Assert
        response.andExpect(status().isNotFound());
        assertThat(command.getLines().get(0).getQuantity()).isEqualTo(1);
    }

    @Test
    void removeLine_shouldReturn204_whenCommandHasOtherLines() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);
        String firstLineId = command.getLines().get(0).getId();
        mockMvc.perform(post(MY_COMMAND_LINES_URL, command.getId())
                        .header(HttpHeaders.AUTHORIZATION, clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"editionId": "%s", "quantity": 2}
                                """.formatted(edition.getId())))
                .andExpect(status().isCreated());

        // Act
        ResultActions response = mockMvc.perform(delete(MY_COMMAND_LINE_URL, command.getId(), firstLineId)
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNoContent());
        mockMvc.perform(get(MY_COMMAND_URL, command.getId()).header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].quantity").value(2));
    }

    @Test
    void removeLine_shouldReturn409_whenItIsTheLastLine() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);
        String lineId = command.getLines().get(0).getId();

        // Act
        ResultActions response = mockMvc.perform(delete(MY_COMMAND_LINE_URL, command.getId(), lineId)
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isConflict());
    }

    // ---------- admin: getAll / getByUser ----------

    @Test
    void getAll_shouldReturn403_whenUserIsClient() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get("/api/commands").header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isForbidden());
    }

    @Test
    void getByUser_shouldReturnCommandsOfUser_whenUserIsAdmin() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get("/api/users/{userId}/commands", client.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(command.getId())));
    }

    // ---------- admin: updateStatus ----------

    @Test
    void updateStatus_shouldMarkPaidAndRemoveItemsFromStock_whenStockIsSufficient() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Command command = dataFactory.createCommand(client, edition, 3);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(command.getId(), """
                {"paid": true}
                """);

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(true));
        assertThat(findStoredStockQuantity()).isEqualTo(STOCK_QUANTITY - 3);
    }

    @Test
    void updateStatus_shouldRemoveItemsOnlyOnce_whenPaymentIsRepeated() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Command command = dataFactory.createCommand(client, edition, 3);
        performUpdateStatusAsAdmin(command.getId(), """
                {"paid": true}
                """).andExpect(status().isOk());

        // Act
        ResultActions response = performUpdateStatusAsAdmin(command.getId(), """
                {"paid": true}
                """);

        // Assert
        response.andExpect(status().isOk());
        assertThat(findStoredStockQuantity()).isEqualTo(STOCK_QUANTITY - 3);
    }

    @Test
    void updateStatus_shouldReturn409AndKeepStock_whenStockIsInsufficient() throws Exception {
        // Arrange
        dataFactory.createStock(edition, 2);
        Command command = dataFactory.createCommand(client, edition, 3);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(command.getId(), """
                {"paid": true}
                """);

        // Assert: nothing is changed, neither the stock nor the command
        response.andExpect(status().isConflict());
        assertThat(findStoredStockQuantity()).isEqualTo(2);
        assertThat(command.isPaid()).isFalse();
    }

    @Test
    void updateStatus_shouldReturn409_whenDeliveryIsRequestedForUnpaidCommand() throws Exception {
        // Arrange
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(command.getId(), """
                {"delivered": true}
                """);

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void updateStatus_shouldPayThenDeliver_whenBothAreRequested() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(command.getId(), """
                {"paid": true, "delivered": true}
                """);

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.paid").value(true))
                .andExpect(jsonPath("$.delivered").value(true));
    }

    @Test
    void updateStatus_shouldReturn400_whenPaidIsSetToFalse() throws Exception {
        // Arrange
        Command command = dataFactory.createPaidCommand(client, edition, 1);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(command.getId(), """
                {"paid": false}
                """);

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.paid").value("can only be set to true"));
    }

    @Test
    void updateStatus_shouldReturn403AndKeepStock_whenClientTriesToMarkItsCommandAsPaid() throws Exception {
        // Arrange: enough stock, so the payment would succeed if security let the client through
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Command command = dataFactory.createCommand(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(patch(COMMAND_URL, command.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"paid": true}
                        """));

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(command.isPaid()).isFalse();
        assertThat(findStoredStockQuantity()).isEqualTo(STOCK_QUANTITY);
    }
}
