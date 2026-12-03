package com.gamesup.game.exception;

import com.gamesup.common.BusinessRuleException;

public class GameHasOrdersException extends BusinessRuleException {

    public GameHasOrdersException(String id) {
        super("Game " + id + " cannot be deleted: one of its editions has been ordered");
    }
}
