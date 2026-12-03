package com.gamesup.game.exception;

import com.gamesup.common.BusinessRuleException;

public class EditionHasOrdersException extends BusinessRuleException {

    public EditionHasOrdersException(String id) {
        super("Edition " + id + " cannot be deleted: it has been ordered");
    }
}
