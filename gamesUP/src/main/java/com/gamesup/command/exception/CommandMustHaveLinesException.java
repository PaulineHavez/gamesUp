package com.gamesup.command.exception;

import com.gamesup.common.BusinessRuleException;

public class CommandMustHaveLinesException extends BusinessRuleException {

    public CommandMustHaveLinesException(String id) {
        super("Command " + id + " must keep at least one line");
    }
}
