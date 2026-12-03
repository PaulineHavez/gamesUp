package com.gamesup.stock.exception;

import com.gamesup.common.ResourceNotFoundException;

public class StockNotFoundException extends ResourceNotFoundException {

    public StockNotFoundException(String editionId) {
        super("Stock not found for edition: " + editionId);
    }
}
