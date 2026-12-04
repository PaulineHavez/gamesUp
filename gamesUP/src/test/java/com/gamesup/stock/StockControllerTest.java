package com.gamesup.stock;

import static com.gamesup.common.TestDataFactory.EDITION_ID;
import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.stock.dto.CreateStockRequest;
import com.gamesup.stock.dto.StockResponse;
import com.gamesup.stock.dto.UpdateStockQuantityRequest;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.stock.exception.StockAlreadyExistsException;
import com.gamesup.stock.exception.StockNotFoundException;

@ExtendWith(MockitoExtension.class)
class StockControllerTest {

    private static final int STOCK_QUANTITY = 10;
    private static final StockResponse STOCK_RESPONSE =
            new StockResponse(EDITION_ID, STOCK_QUANTITY, InventoryStatus.AVAILABLE, FIXED_DATE, FIXED_DATE);

    @Mock
    private StockService stockService;

    @InjectMocks
    private StockController stockController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithStockLocation_whenEditionHasNoStock() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/editions/" + EDITION_ID + "/stock");
        CreateStockRequest request = new CreateStockRequest(STOCK_QUANTITY);
        when(stockService.create(EDITION_ID, request)).thenReturn(STOCK_RESPONSE);

        // Act
        ResponseEntity<StockResponse> response = stockController.create(EDITION_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        // One stock per edition: its address is the creation URL itself
        assertThat(response.getHeaders().getLocation())
                .isEqualTo(URI.create("http://localhost/api/editions/" + EDITION_ID + "/stock"));
        assertThat(response.getBody()).isEqualTo(STOCK_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenEditionAlreadyHasStock() {
        // Arrange
        CreateStockRequest request = new CreateStockRequest(STOCK_QUANTITY);
        when(stockService.create(EDITION_ID, request)).thenThrow(new StockAlreadyExistsException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> stockController.create(EDITION_ID, request))
                .isInstanceOf(StockAlreadyExistsException.class);
    }

    // ---------- getByEdition ----------

    @Test
    void getByEdition_shouldReturn200WithStock_whenStockExists() {
        // Arrange
        when(stockService.getByEdition(EDITION_ID)).thenReturn(STOCK_RESPONSE);

        // Act
        ResponseEntity<StockResponse> response = stockController.getByEdition(EDITION_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(STOCK_RESPONSE);
    }

    @Test
    void getByEdition_shouldThrowException_whenStockDoesNotExist() {
        // Arrange
        when(stockService.getByEdition(EDITION_ID)).thenThrow(new StockNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> stockController.getByEdition(EDITION_ID))
                .isInstanceOf(StockNotFoundException.class);
    }

    // ---------- updateQuantity ----------

    @Test
    void updateQuantity_shouldReturn200WithStock_whenStockIsSufficient() {
        // Arrange
        UpdateStockQuantityRequest request = new UpdateStockQuantityRequest(5);
        when(stockService.updateQuantity(EDITION_ID, request)).thenReturn(STOCK_RESPONSE);

        // Act
        ResponseEntity<StockResponse> response = stockController.updateQuantity(EDITION_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(STOCK_RESPONSE);
    }

    @Test
    void updateQuantity_shouldThrowException_whenStockIsInsufficient() {
        // Arrange
        UpdateStockQuantityRequest request = new UpdateStockQuantityRequest(-20);
        when(stockService.updateQuantity(EDITION_ID, request))
                .thenThrow(new InsufficientStockException(EDITION_ID, 20, STOCK_QUANTITY));

        // Act & Assert
        assertThatThrownBy(() -> stockController.updateQuantity(EDITION_ID, request))
                .isInstanceOf(InsufficientStockException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldReturn204_whenStockExists() {
        // Act
        ResponseEntity<Void> response = stockController.delete(EDITION_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(stockService).delete(EDITION_ID);
    }

    @Test
    void delete_shouldThrowException_whenStockDoesNotExist() {
        // Arrange
        doThrow(new StockNotFoundException(EDITION_ID)).when(stockService).delete(EDITION_ID);

        // Act & Assert
        assertThatThrownBy(() -> stockController.delete(EDITION_ID))
                .isInstanceOf(StockNotFoundException.class);
    }
}
