package com.gamesup.stock.exception;

import com.gamesup.common.ResourceConflictException;

public class StockAlreadyExistsException extends ResourceConflictException {

    public StockAlreadyExistsException(String editionId) {
        super("Edition " + editionId + " already has a stock: update its quantity instead");
    }
}
