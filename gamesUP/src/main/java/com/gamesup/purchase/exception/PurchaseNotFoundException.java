package com.gamesup.purchase.exception;

import com.gamesup.common.ResourceNotFoundException;

public class PurchaseNotFoundException extends ResourceNotFoundException {

    public PurchaseNotFoundException(String id) {
        super("Purchase not found: " + id);
    }
}
