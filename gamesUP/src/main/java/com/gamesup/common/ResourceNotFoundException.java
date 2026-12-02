package com.gamesup.common;

/**
 * Base class for "resource does not exist" errors, mapped to 404 by GlobalExceptionHandler.
 */
public abstract class ResourceNotFoundException extends RuntimeException {

    protected ResourceNotFoundException(String message) {
        super(message);
    }
}
