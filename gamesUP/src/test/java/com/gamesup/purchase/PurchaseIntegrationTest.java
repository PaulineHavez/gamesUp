package com.gamesup.purchase;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.gamesup.common.IntegrationTest;
import com.gamesup.common.IntegrationTestDataFactory;
import com.gamesup.common.IntegrationTestTokens;
import com.gamesup.game.Edition;
import com.gamesup.stock.StockRepository;
import com.gamesup.user.User;
import com.jayway.jsonpath.JsonPath;

/**
 * Integration tests for the purchases: the client manages their own purchases under /api/me/purchases,
 * the admin sees all purchases and changes their status (payment removes the items from the stock).
 * Real controllers, services, security and MySQL container.
 */
@IntegrationTest
class PurchaseIntegrationTest {

    private static final String MY_PURCHASES_URL = "/api/me/purchases";
    private static final String MY_PURCHASE_URL = "/api/me/purchases/{id}";
    private static final String MY_PURCHASE_LINES_URL = "/api/me/purchases/{purchaseId}/lines";
    private static final String MY_PURCHASE_LINE_URL = "/api/me/purchases/{purchaseId}/lines/{lineId}";
    private static final String PURCHASE_URL = "/api/purchases/{id}";
    private static final int STOCK_QUANTITY = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private IntegrationTestTokens tokens;

    @Autowired
    private PurchaseRepository purchaseRepository;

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
        clientToken = tokens.bearerTokenFor(client);
        otherClient = dataFactory.createOtherClient();
        otherClientToken = tokens.bearerTokenFor(otherClient);
        adminToken = tokens.bearerTokenFor(dataFactory.createAdmin());
        edition = dataFactory.createEdition();
    }

    /** Sends a purchase creation of the client with the given JSON body. */
    private ResultActions performCreate(String body) throws Exception {
        return mockMvc.perform(post(MY_PURCHASES_URL)
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** Sends a status change of the purchase as admin, with the given JSON body. */
    private ResultActions performUpdateStatusAsAdmin(String purchaseId, String body) throws Exception {
        return mockMvc.perform(patch(PURCHASE_URL, purchaseId)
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
        String purchaseId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .isEqualTo("http://localhost/api/me/purchases/" + purchaseId);
        assertThat(purchaseRepository.findByIdAndUserId(purchaseId, client.getId())).isPresent();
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
    void create_shouldReturn400_whenPurchaseHasNoLine() throws Exception {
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
        long purchaseCountBefore = purchaseRepository.count();

        // Act
        ResultActions response = mockMvc.perform(post(MY_PURCHASES_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"lines": [{"editionId": "%s", "quantity": 1}]}
                        """.formatted(edition.getId())));

        // Assert: the request is stopped by security, no purchase is saved
        response.andExpect(status().isUnauthorized());
        assertThat(purchaseRepository.count()).isEqualTo(purchaseCountBefore);
    }

    // ---------- getAll / getById ----------

    @Test
    void getAll_shouldReturnOnlyPurchasesOfTokenUser() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);
        dataFactory.createPurchase(otherClient, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get(MY_PURCHASES_URL).header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(purchase.getId())));
    }

    @Test
    void getById_shouldReturn200_whenPurchaseBelongsToTokenUser() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get(MY_PURCHASE_URL, purchase.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(purchase.getId()));
    }

    @Test
    void getById_shouldReturn404_whenPurchaseBelongsToAnotherUser() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act: 404 and not 403, so the other user does not even learn that the purchase exists
        ResultActions response = mockMvc.perform(get(MY_PURCHASE_URL, purchase.getId())
                .header(HttpHeaders.AUTHORIZATION, otherClientToken));

        // Assert
        response.andExpect(status().isNotFound());
    }

    // ---------- lines ----------

    @Test
    void addLine_shouldReturn201WithLineLocation_whenPurchaseIsNotPaid() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(post(MY_PURCHASE_LINES_URL, purchase.getId())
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
                .isEqualTo("http://localhost/api/me/purchases/" + purchase.getId() + "/lines/" + lineId);
        mockMvc.perform(get(MY_PURCHASE_URL, purchase.getId()).header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(jsonPath("$.lines.length()").value(2));
    }

    @Test
    void addLine_shouldReturn409_whenPurchaseIsPaid() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPaidPurchase(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(post(MY_PURCHASE_LINES_URL, purchase.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"editionId": "%s", "quantity": 1}
                        """.formatted(edition.getId())));

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void getLine_shouldReturn404_whenLineIsNotInPurchase() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get(MY_PURCHASE_LINE_URL, purchase.getId(), "unknown-line")
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNotFound());
    }

    @Test
    void changeLineQuantity_shouldReturn200WithNewTotal_whenPurchaseIsNotPaid() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);
        String lineId = purchase.getLines().get(0).getId();

        // Act
        ResultActions response = mockMvc.perform(put(MY_PURCHASE_LINE_URL, purchase.getId(), lineId)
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
    void changeLineQuantity_shouldReturn404_whenPurchaseBelongsToAnotherUser() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);
        String lineId = purchase.getLines().get(0).getId();

        // Act
        ResultActions response = mockMvc.perform(put(MY_PURCHASE_LINE_URL, purchase.getId(), lineId)
                .header(HttpHeaders.AUTHORIZATION, otherClientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantity": 3}
                        """));

        // Assert
        response.andExpect(status().isNotFound());
        assertThat(purchase.getLines().get(0).getQuantity()).isEqualTo(1);
    }

    @Test
    void removeLine_shouldReturn204_whenPurchaseHasOtherLines() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);
        String firstLineId = purchase.getLines().get(0).getId();
        mockMvc.perform(post(MY_PURCHASE_LINES_URL, purchase.getId())
                        .header(HttpHeaders.AUTHORIZATION, clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"editionId": "%s", "quantity": 2}
                                """.formatted(edition.getId())))
                .andExpect(status().isCreated());

        // Act
        ResultActions response = mockMvc.perform(delete(MY_PURCHASE_LINE_URL, purchase.getId(), firstLineId)
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isNoContent());
        mockMvc.perform(get(MY_PURCHASE_URL, purchase.getId()).header(HttpHeaders.AUTHORIZATION, clientToken))
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].quantity").value(2));
    }

    @Test
    void removeLine_shouldReturn409_whenItIsTheLastLine() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);
        String lineId = purchase.getLines().get(0).getId();

        // Act
        ResultActions response = mockMvc.perform(delete(MY_PURCHASE_LINE_URL, purchase.getId(), lineId)
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isConflict());
    }

    // ---------- admin: getAll / getByUser ----------

    @Test
    void getAll_shouldReturn403_whenUserIsClient() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get("/api/purchases").header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isForbidden());
    }

    @Test
    void getByUser_shouldReturnPurchasesOfUser_whenUserIsAdmin() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(get("/api/users/{userId}/purchases", client.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(purchase.getId())));
    }

    // ---------- admin: updateStatus ----------

    @Test
    void updateStatus_shouldMarkPaidAndRemoveItemsFromStock_whenStockIsSufficient() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Purchase purchase = dataFactory.createPurchase(client, edition, 3);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(purchase.getId(), """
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
        Purchase purchase = dataFactory.createPurchase(client, edition, 3);
        performUpdateStatusAsAdmin(purchase.getId(), """
                {"paid": true}
                """).andExpect(status().isOk());

        // Act
        ResultActions response = performUpdateStatusAsAdmin(purchase.getId(), """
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
        Purchase purchase = dataFactory.createPurchase(client, edition, 3);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(purchase.getId(), """
                {"paid": true}
                """);

        // Assert: nothing is changed, neither the stock nor the purchase
        response.andExpect(status().isConflict());
        assertThat(findStoredStockQuantity()).isEqualTo(2);
        assertThat(purchase.isPaid()).isFalse();
    }

    @Test
    void updateStatus_shouldReturn409_whenDeliveryIsRequestedForUnpaidPurchase() throws Exception {
        // Arrange
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(purchase.getId(), """
                {"delivered": true}
                """);

        // Assert
        response.andExpect(status().isConflict());
    }

    @Test
    void updateStatus_shouldPayThenDeliver_whenBothAreRequested() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(purchase.getId(), """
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
        Purchase purchase = dataFactory.createPaidPurchase(client, edition, 1);

        // Act
        ResultActions response = performUpdateStatusAsAdmin(purchase.getId(), """
                {"paid": false}
                """);

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.paid").value("can only be set to true"));
    }

    @Test
    void updateStatus_shouldReturn403AndKeepStock_whenClientTriesToMarkItsPurchaseAsPaid() throws Exception {
        // Arrange: enough stock, so the payment would succeed if security let the client through
        dataFactory.createStock(edition, STOCK_QUANTITY);
        Purchase purchase = dataFactory.createPurchase(client, edition, 1);

        // Act
        ResultActions response = mockMvc.perform(patch(PURCHASE_URL, purchase.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"paid": true}
                        """));

        // Assert
        response.andExpect(status().isForbidden());
        assertThat(purchase.isPaid()).isFalse();
        assertThat(findStoredStockQuantity()).isEqualTo(STOCK_QUANTITY);
    }
}
