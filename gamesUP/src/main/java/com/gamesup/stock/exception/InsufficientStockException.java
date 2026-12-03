package com.gamesup.stock.exception;

import com.gamesup.common.BusinessRuleException;

public class InsufficientStockException extends BusinessRuleException {

    public InsufficientStockException(String editionId, int requestedQuantity, int availableQuantity) {
        super("Not enough stock for edition " + editionId + ": requested " + requestedQuantity
                + ", available " + availableQuantity);
    }
}
