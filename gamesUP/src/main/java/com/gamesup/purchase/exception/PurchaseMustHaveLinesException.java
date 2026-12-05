package com.gamesup.purchase.exception;

import com.gamesup.common.BusinessRuleException;

public class PurchaseMustHaveLinesException extends BusinessRuleException {

    public PurchaseMustHaveLinesException(String id) {
        super("Purchase " + id + " must keep at least one line");
    }
}
