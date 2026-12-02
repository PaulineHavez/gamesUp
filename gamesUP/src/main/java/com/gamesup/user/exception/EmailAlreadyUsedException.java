package com.gamesup.user.exception;

import com.gamesup.common.ResourceConflictException;

public class EmailAlreadyUsedException extends ResourceConflictException {

    public EmailAlreadyUsedException(String email) {
        super("Email already in use: " + email);
    }
}
