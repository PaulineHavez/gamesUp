package com.gamesup.stock;

import static com.gamesup.TestDataFactory.EDITION_ID;
import static com.gamesup.TestDataFactory.FIXED_DATE;
import static com.gamesup.TestDataFactory.OTHER_EDITION_ID;
import static com.gamesup.TestDataFactory.createEdition;
import static com.gamesup.TestDataFactory.createOtherEdition;
import static com.gamesup.TestDataFactory.createStock;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.gamesup.game.Edition;
import com.gamesup.game.EditionService;
import com.gamesup.game.exception.EditionNotFoundException;
import com.gamesup.stock.dto.CreateStockRequest;
import com.gamesup.stock.dto.StockResponse;
import com.gamesup.stock.dto.UpdateStockQuantityRequest;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.stock.exception.StockAlreadyExistsException;
import com.gamesup.stock.exception.StockNotFoundException;

@ExtendWith(MockitoExtension.class)
class StockServiceTest {

    @Mock
    private StockRepository stockRepository;

    @Mock
    private EditionService editionService;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final StockMapper stockMapper = new StockMapper();

    private StockService stockService;

    @BeforeEach
    void setUp() {
        stockService = new StockService(stockRepository, stockMapper, editionService);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveAvailableStock_whenQuantityIsPositive() {
        // Arrange
        Edition edition = createEdition();
        CreateStockRequest request = new CreateStockRequest(10);
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(edition);
        when(stockRepository.existsById(EDITION_ID)).thenReturn(false);
        when(stockRepository.saveAndFlush(any(Stock.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        StockResponse result = stockService.create(EDITION_ID, request);

        // Assert
        ArgumentCaptor<Stock> savedStock = ArgumentCaptor.forClass(Stock.class);
        verify(stockRepository).saveAndFlush(savedStock.capture());
        assertThat(savedStock.getValue().getEdition()).isSameAs(edition);
        assertThat(result.quantity()).isEqualTo(10);
        assertThat(result.status()).isEqualTo(InventoryStatus.AVAILABLE);
    }

    @Test
    void create_shouldSaveUnavailableStock_whenQuantityIsZero() {
        // Arrange
        CreateStockRequest request = new CreateStockRequest(0);
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(createEdition());
        when(stockRepository.existsById(EDITION_ID)).thenReturn(false);
        when(stockRepository.saveAndFlush(any(Stock.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        StockResponse result = stockService.create(EDITION_ID, request);

        // Assert
        assertThat(result.quantity()).isZero();
        assertThat(result.status()).isEqualTo(InventoryStatus.UNAVAILABLE);
    }

    @Test
    void create_shouldThrowException_whenEditionDoesNotExist() {
        // Arrange
        CreateStockRequest request = new CreateStockRequest(10);
        when(editionService.findEditionOrThrow(EDITION_ID)).thenThrow(new EditionNotFoundException(EDITION_ID));

        // Act & Assert
        assertThatThrownBy(() -> stockService.create(EDITION_ID, request))
                .isInstanceOf(EditionNotFoundException.class);
        verify(stockRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_shouldThrowException_whenEditionAlreadyHasStock() {
        // Arrange
        CreateStockRequest request = new CreateStockRequest(10);
        when(editionService.findEditionOrThrow(EDITION_ID)).thenReturn(createEdition());
        when(stockRepository.existsById(EDITION_ID)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> stockService.create(EDITION_ID, request))
                .isInstanceOf(StockAlreadyExistsException.class)
                .hasMessageContaining(EDITION_ID);
        verify(stockRepository, never()).saveAndFlush(any());
    }

    // ---------- getByEdition ----------

    @Test
    void getByEdition_shouldReturnStock_whenStockExists() {
        // Arrange
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(createStock(createEdition(), 5)));

        // Act
        StockResponse result = stockService.getByEdition(EDITION_ID);

        // Assert
        assertThat(result).isEqualTo(
                new StockResponse(EDITION_ID, 5, InventoryStatus.AVAILABLE, FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getByEdition_shouldThrowException_whenStockDoesNotExist() {
        // Arrange
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> stockService.getByEdition(EDITION_ID))
                .isInstanceOf(StockNotFoundException.class)
                .hasMessageContaining(EDITION_ID);
    }

    // ---------- updateQuantity ----------

    @Test
    void updateQuantity_shouldIncreaseQuantity_whenChangeIsPositive() {
        // Arrange
        Stock stock = createStock(createEdition(), 5);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(stock));
        when(stockRepository.saveAndFlush(stock)).thenReturn(stock);

        // Act
        StockResponse result = stockService.updateQuantity(EDITION_ID, new UpdateStockQuantityRequest(3));

        // Assert
        assertThat(result.quantity()).isEqualTo(8);
        assertThat(result.status()).isEqualTo(InventoryStatus.AVAILABLE);
    }

    @Test
    void updateQuantity_shouldMakeStockAvailable_whenItemsAreAddedToEmptyStock() {
        // Arrange
        Stock stock = createStock(createEdition(), 0);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(stock));
        when(stockRepository.saveAndFlush(stock)).thenReturn(stock);

        // Act
        StockResponse result = stockService.updateQuantity(EDITION_ID, new UpdateStockQuantityRequest(2));

        // Assert
        assertThat(result.quantity()).isEqualTo(2);
        assertThat(result.status()).isEqualTo(InventoryStatus.AVAILABLE);
    }

    @Test
    void updateQuantity_shouldDecreaseQuantity_whenChangeIsNegativeAndStockIsEnough() {
        // Arrange
        Stock stock = createStock(createEdition(), 5);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(stock));
        when(stockRepository.saveAndFlush(stock)).thenReturn(stock);

        // Act
        StockResponse result = stockService.updateQuantity(EDITION_ID, new UpdateStockQuantityRequest(-2));

        // Assert
        assertThat(result.quantity()).isEqualTo(3);
        assertThat(result.status()).isEqualTo(InventoryStatus.AVAILABLE);
    }

    @Test
    void updateQuantity_shouldMakeStockUnavailable_whenAllItemsAreRemoved() {
        // Arrange
        Stock stock = createStock(createEdition(), 5);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(stock));
        when(stockRepository.saveAndFlush(stock)).thenReturn(stock);

        // Act
        StockResponse result = stockService.updateQuantity(EDITION_ID, new UpdateStockQuantityRequest(-5));

        // Assert
        assertThat(result.quantity()).isZero();
        assertThat(result.status()).isEqualTo(InventoryStatus.UNAVAILABLE);
    }

    @Test
    void updateQuantity_shouldThrowException_whenMoreItemsAreRemovedThanInStock() {
        // Arrange
        Stock stock = createStock(createEdition(), 2);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(stock));

        // Act & Assert
        assertThatThrownBy(() -> stockService.updateQuantity(EDITION_ID, new UpdateStockQuantityRequest(-3)))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining(EDITION_ID)
                .hasMessageContaining("requested 3")
                .hasMessageContaining("available 2");
        assertThat(stock.getQuantity()).isEqualTo(2);
    }

    @Test
    void updateQuantity_shouldThrowException_whenStockDoesNotExist() {
        // Arrange
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> stockService.updateQuantity(EDITION_ID, new UpdateStockQuantityRequest(3)))
                .isInstanceOf(StockNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldDeleteStock_whenStockExists() {
        // Arrange
        Stock stock = createStock(createEdition(), 5);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(stock));

        // Act
        stockService.delete(EDITION_ID);

        // Assert
        verify(stockRepository).delete(stock);
    }

    @Test
    void delete_shouldThrowException_whenStockDoesNotExist() {
        // Arrange
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> stockService.delete(EDITION_ID))
                .isInstanceOf(StockNotFoundException.class);
        verify(stockRepository, never()).delete(any(Stock.class));
    }

    // ---------- removePurchasedQuantities ----------

    @Test
    void removePurchasedQuantities_shouldDecreaseEveryStock_whenAllStocksAreEnough() {
        // Arrange
        Stock firstStock = createStock(createEdition(), 5);
        Stock secondStock = createStock(createOtherEdition(), 1);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(firstStock));
        when(stockRepository.findById(OTHER_EDITION_ID)).thenReturn(Optional.of(secondStock));

        // Act
        stockService.removePurchasedQuantities(Map.of(EDITION_ID, 2, OTHER_EDITION_ID, 1));

        // Assert
        assertThat(firstStock.getQuantity()).isEqualTo(3);
        assertThat(firstStock.getStatus()).isEqualTo(InventoryStatus.AVAILABLE);
        assertThat(secondStock.getQuantity()).isZero();
        assertThat(secondStock.getStatus()).isEqualTo(InventoryStatus.UNAVAILABLE);
    }

    @Test
    void removePurchasedQuantities_shouldChangeNothing_whenOneStockIsNotEnough() {
        // Arrange
        Stock firstStock = createStock(createEdition(), 5);
        Stock secondStock = createStock(createOtherEdition(), 1);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(firstStock));
        when(stockRepository.findById(OTHER_EDITION_ID)).thenReturn(Optional.of(secondStock));
        // Ordered map: the valid stock is checked first, then the insufficient one
        Map<String, Integer> quantitiesByEditionId = new LinkedHashMap<>();
        quantitiesByEditionId.put(EDITION_ID, 2);
        quantitiesByEditionId.put(OTHER_EDITION_ID, 4);

        // Act & Assert
        assertThatThrownBy(() -> stockService.removePurchasedQuantities(quantitiesByEditionId))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining(OTHER_EDITION_ID)
                .hasMessageContaining("requested 4")
                .hasMessageContaining("available 1");
        // All or nothing: the first stock is not decreased either
        assertThat(firstStock.getQuantity()).isEqualTo(5);
        assertThat(secondStock.getQuantity()).isEqualTo(1);
    }

    @Test
    void removePurchasedQuantities_shouldThrowException_whenEditionHasNoStock() {
        // Arrange
        Stock firstStock = createStock(createEdition(), 5);
        when(stockRepository.findById(EDITION_ID)).thenReturn(Optional.of(firstStock));
        when(stockRepository.findById(OTHER_EDITION_ID)).thenReturn(Optional.empty());
        Map<String, Integer> quantitiesByEditionId = new LinkedHashMap<>();
        quantitiesByEditionId.put(EDITION_ID, 2);
        quantitiesByEditionId.put(OTHER_EDITION_ID, 1);

        // Act & Assert
        // A missing stock is reported as "available 0", not as a 404
        assertThatThrownBy(() -> stockService.removePurchasedQuantities(quantitiesByEditionId))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining(OTHER_EDITION_ID)
                .hasMessageContaining("available 0");
        assertThat(firstStock.getQuantity()).isEqualTo(5);
    }
}
