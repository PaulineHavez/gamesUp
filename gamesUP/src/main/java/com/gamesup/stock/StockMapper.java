package com.gamesup.stock;

import org.springframework.stereotype.Component;

import com.gamesup.game.Edition;
import com.gamesup.stock.dto.CreateStockRequest;
import com.gamesup.stock.dto.StockResponse;

@Component
public class StockMapper {

    /** The edition is loaded by StockService; the status is derived from the quantity. */
    public Stock toEntity(CreateStockRequest request, Edition edition) {
        return new Stock(request.quantity(), edition, null, null);
    }

    public StockResponse toResponse(Stock stock) {
        return new StockResponse(
                stock.getId(),
                stock.getQuantity(),
                stock.getStatus(),
                stock.getCreatedAt(),
                stock.getUpdatedAt());
    }
}
