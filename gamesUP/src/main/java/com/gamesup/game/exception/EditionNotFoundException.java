package com.gamesup.game.exception;

import com.gamesup.common.ResourceNotFoundException;

public class EditionNotFoundException extends ResourceNotFoundException {

    public EditionNotFoundException(String id) {
        super("Edition not found: " + id);
    }
}
