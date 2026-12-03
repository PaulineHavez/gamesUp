package com.gamesup.command.exception;

import com.gamesup.common.ResourceNotFoundException;

public class CommandNotFoundException extends ResourceNotFoundException {

    public CommandNotFoundException(String id) {
        super("Command not found: " + id);
    }
}
