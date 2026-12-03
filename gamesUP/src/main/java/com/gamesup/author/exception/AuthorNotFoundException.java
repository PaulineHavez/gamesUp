package com.gamesup.author.exception;

import com.gamesup.common.ResourceNotFoundException;

public class AuthorNotFoundException extends ResourceNotFoundException {

    public AuthorNotFoundException(String id) {
        super("Author not found: " + id);
    }
}
