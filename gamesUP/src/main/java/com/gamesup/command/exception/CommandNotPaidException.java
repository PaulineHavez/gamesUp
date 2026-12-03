package com.gamesup.command.exception;

import com.gamesup.common.BusinessRuleException;

public class CommandNotPaidException extends BusinessRuleException {

    public CommandNotPaidException(String id) {
        super("Command " + id + " cannot be delivered: it has not been paid");
    }
}
