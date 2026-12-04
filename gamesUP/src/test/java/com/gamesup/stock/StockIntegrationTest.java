package com.gamesup.stock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.IntegrationTestDataFactory;
import com.gamesup.TestcontainersConfiguration;
import com.gamesup.game.Edition;

/**
 * Integration tests for the stock of an edition: real controller, service, security and MySQL container.
 * The stock is reserved to admins, even for reading.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@Transactional // Roll back after each test: tests stay independent
class StockIntegrationTest {

    private static final String STOCK_URL = "/api/editions/{editionId}/stock";
    private static final int STOCK_QUANTITY = 10;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IntegrationTestDataFactory dataFactory;

    @Autowired
    private StockRepository stockRepository;

    private String adminToken;
    private Edition edition;

    @BeforeEach
    void setUp() {
        adminToken = dataFactory.bearerTokenFor(dataFactory.createAdmin());
        edition = dataFactory.createEdition();
    }

    /** Sends a quantity change as admin for the edition of the test. */
    private ResultActions performUpdateQuantity(int quantityChange) throws Exception {
        return mockMvc.perform(patch(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantityChange": %d}
                        """.formatted(quantityChange)));
    }

    /** Returns the quantity stored in the database for the edition of the test. */
    private int findStoredQuantity() {
        return stockRepository.findById(edition.getId()).orElseThrow().getQuantity();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithStockLocation_whenEditionHasNoStock() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantity": 10}
                        """));

        // Assert
        response.andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION,
                        "http://localhost/api/editions/" + edition.getId() + "/stock"))
                .andExpect(jsonPath("$.editionId").value(edition.getId()))
                .andExpect(jsonPath("$.quantity").value(STOCK_QUANTITY))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
        assertThat(findStoredQuantity()).isEqualTo(STOCK_QUANTITY);
    }

    @Test
    void create_shouldReturn409_whenEditionAlreadyHasStock() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = mockMvc.perform(post(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantity": 5}
                        """));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(findStoredQuantity()).isEqualTo(STOCK_QUANTITY);
    }

    @Test
    void create_shouldReturn400_whenQuantityIsNegative() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(post(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"quantity": -1}
                        """));

        // Assert
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());
    }

    // ---------- getByEdition ----------

    @Test
    void getByEdition_shouldReturn200_whenUserIsAdmin() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = mockMvc.perform(get(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(STOCK_QUANTITY));
    }

    @Test
    void getByEdition_shouldReturn403_whenUserIsClient() throws Exception {
        // Arrange: the catalog is public, but not its stock
        dataFactory.createStock(edition, STOCK_QUANTITY);
        String clientToken = dataFactory.bearerTokenFor(dataFactory.createClient());

        // Act
        ResultActions response = mockMvc.perform(get(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, clientToken));

        // Assert
        response.andExpect(status().isForbidden());
    }

    @Test
    void getByEdition_shouldReturn401_whenTokenIsMissing() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(STOCK_URL, edition.getId()));

        // Assert
        response.andExpect(status().isUnauthorized());
    }

    @Test
    void getByEdition_shouldReturn404_whenEditionHasNoStock() throws Exception {
        // Act
        ResultActions response = mockMvc.perform(get(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNotFound());
    }

    // ---------- updateQuantity ----------

    @Test
    void updateQuantity_shouldAddItems_whenChangeIsPositive() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = performUpdateQuantity(5);

        // Assert
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(15));
        assertThat(findStoredQuantity()).isEqualTo(15);
    }

    @Test
    void updateQuantity_shouldRemoveItems_whenStockIsSufficient() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = performUpdateQuantity(-STOCK_QUANTITY);

        // Assert: the last items are removed, so the edition is no longer available
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(0))
                .andExpect(jsonPath("$.status").value("UNAVAILABLE"));
    }

    @Test
    void updateQuantity_shouldReturn409AndKeepQuantity_whenStockIsInsufficient() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = performUpdateQuantity(-(STOCK_QUANTITY + 1));

        // Assert
        response.andExpect(status().isConflict());
        assertThat(findStoredQuantity()).isEqualTo(STOCK_QUANTITY);
    }

    @Test
    void updateQuantity_shouldReturn400_whenChangeIsZero() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = performUpdateQuantity(0);

        // Assert
        response.andExpect(status().isBadRequest());
        assertThat(findStoredQuantity()).isEqualTo(STOCK_QUANTITY);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204AndRemoveStock_whenStockExists() throws Exception {
        // Arrange
        dataFactory.createStock(edition, STOCK_QUANTITY);

        // Act
        ResultActions response = mockMvc.perform(delete(STOCK_URL, edition.getId())
                .header(HttpHeaders.AUTHORIZATION, adminToken));

        // Assert
        response.andExpect(status().isNoContent());
        assertThat(stockRepository.existsById(edition.getId())).isFalse();
    }
}
