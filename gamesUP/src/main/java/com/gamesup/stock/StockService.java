package com.gamesup.stock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.game.Edition;
import com.gamesup.game.EditionService;
import com.gamesup.stock.dto.CreateStockRequest;
import com.gamesup.stock.dto.StockResponse;
import com.gamesup.stock.dto.UpdateStockQuantityRequest;
import com.gamesup.stock.exception.InsufficientStockException;
import com.gamesup.stock.exception.StockAlreadyExistsException;
import com.gamesup.stock.exception.StockNotFoundException;

/**
 * A stock's id is its edition's id (@MapsId): every method takes the edition id.
 */
@Service
public class StockService {

    private final StockRepository stockRepository;
    private final StockMapper stockMapper;
    private final EditionService editionService;

    public StockService(StockRepository stockRepository, StockMapper stockMapper, EditionService editionService) {
        this.stockRepository = stockRepository;
        this.stockMapper = stockMapper;
        this.editionService = editionService;
    }

    @Transactional
    public StockResponse create(String editionId, CreateStockRequest request) {
        Edition edition = editionService.findEditionOrThrow(editionId);
        if (stockRepository.existsById(editionId)) {
            throw new StockAlreadyExistsException(editionId);
        }
        Stock stock = stockMapper.toEntity(request, edition);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return stockMapper.toResponse(stockRepository.saveAndFlush(stock));
    }

    @Transactional(readOnly = true)
    public StockResponse getByEdition(String editionId) {
        return stockMapper.toResponse(findStockOrThrow(editionId));
    }

    /**
     * @throws InsufficientStockException if more items are removed than the stock holds
     */
    @Transactional
    public StockResponse updateQuantity(String editionId, UpdateStockQuantityRequest request) {
        Stock stock = findStockOrThrow(editionId);
        int quantityChange = request.quantityChange();
        if (quantityChange > 0) {
            stock.increaseQuantity(quantityChange);
        } else {
            int quantityToRemove = -quantityChange;
            ensureEnoughQuantity(stock, quantityToRemove);
            stock.decreaseQuantity(quantityToRemove);
        }
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        stockRepository.flush();
        return stockMapper.toResponse(stock);
    }

    @Transactional
    public void delete(String editionId) {
        stockRepository.delete(findStockOrThrow(editionId));
    }

    /**
     * Removes the purchased quantities from several stocks, all or nothing: every stock is
     * checked before any is changed, so a missing item leaves all stocks untouched.
     *
     * @param quantitiesByEditionId total quantity to remove per edition id
     * @throws InsufficientStockException if an edition has no stock or not enough items
     */
    @Transactional
    public void removePurchasedQuantities(Map<String, Integer> quantitiesByEditionId) {
        List<Stock> stocks = new ArrayList<>();
        for (Map.Entry<String, Integer> purchase : quantitiesByEditionId.entrySet()) {
            String editionId = purchase.getKey();
            int quantity = purchase.getValue();
            Stock stock = stockRepository.findById(editionId)
                    .orElseThrow(() -> new InsufficientStockException(editionId, quantity, 0));
            ensureEnoughQuantity(stock, quantity);
            stocks.add(stock);
        }
        for (Stock stock : stocks) {
            stock.decreaseQuantity(quantitiesByEditionId.get(stock.getId()));
        }
    }

    private void ensureEnoughQuantity(Stock stock, int requestedQuantity) {
        if (!stock.isAvailable(requestedQuantity)) {
            throw new InsufficientStockException(stock.getId(), requestedQuantity, stock.getQuantity());
        }
    }

    private Stock findStockOrThrow(String editionId) {
        return stockRepository.findById(editionId)
                .orElseThrow(() -> new StockNotFoundException(editionId));
    }
}
