package com.gamesup.publisher.exception;

import com.gamesup.common.ResourceConflictException;

public class SiretNumberAlreadyUsedException extends ResourceConflictException {

    public SiretNumberAlreadyUsedException(String siretNumber) {
        super("Siret number already in use: " + siretNumber);
    }
}
