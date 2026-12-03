package com.gamesup.game.exception;

import com.gamesup.common.ResourceConflictException;

public class EanAlreadyUsedException extends ResourceConflictException {

    public EanAlreadyUsedException(String ean) {
        super("EAN already in use: " + ean);
    }
}
