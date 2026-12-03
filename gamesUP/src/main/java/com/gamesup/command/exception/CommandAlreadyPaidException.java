package com.gamesup.command.exception;

import com.gamesup.common.BusinessRuleException;

public class CommandAlreadyPaidException extends BusinessRuleException {

    public CommandAlreadyPaidException(String id) {
        super("Command " + id + " has been paid: its lines can no longer change");
    }
}
