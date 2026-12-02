package com.gamesup.user.exception;

import com.gamesup.common.ResourceNotFoundException;

public class UserNotFoundException extends ResourceNotFoundException {

    public UserNotFoundException(String id) {
        super("User not found: " + id);
    }
}
