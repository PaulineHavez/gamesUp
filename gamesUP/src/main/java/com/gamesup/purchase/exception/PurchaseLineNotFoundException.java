package com.gamesup.purchase.exception;

import com.gamesup.common.ResourceNotFoundException;

public class PurchaseLineNotFoundException extends ResourceNotFoundException {

    public PurchaseLineNotFoundException(String purchaseId, String lineId) {
        super("Line " + lineId + " not found in purchase " + purchaseId);
    }
}
