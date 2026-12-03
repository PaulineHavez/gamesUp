package com.gamesup.command.exception;

import com.gamesup.common.ResourceNotFoundException;

public class CommandLineNotFoundException extends ResourceNotFoundException {

    public CommandLineNotFoundException(String commandId, String lineId) {
        super("Line " + lineId + " not found in command " + commandId);
    }
}
