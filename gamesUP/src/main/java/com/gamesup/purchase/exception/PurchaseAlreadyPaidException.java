package com.gamesup.purchase.exception;

import com.gamesup.common.BusinessRuleException;

public class PurchaseAlreadyPaidException extends BusinessRuleException {

    public PurchaseAlreadyPaidException(String id) {
        super("Purchase " + id + " has been paid: its lines can no longer change");
    }
}
