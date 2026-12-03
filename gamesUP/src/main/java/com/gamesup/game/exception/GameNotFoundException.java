package com.gamesup.game.exception;

import com.gamesup.common.ResourceNotFoundException;

public class GameNotFoundException extends ResourceNotFoundException {

    public GameNotFoundException(String id) {
        super("Game not found: " + id);
    }
}
