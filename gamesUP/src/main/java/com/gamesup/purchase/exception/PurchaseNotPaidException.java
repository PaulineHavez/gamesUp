package com.gamesup.purchase.exception;

import com.gamesup.common.BusinessRuleException;

public class PurchaseNotPaidException extends BusinessRuleException {

    public PurchaseNotPaidException(String id) {
        super("Purchase " + id + " cannot be delivered: it has not been paid");
    }
}
