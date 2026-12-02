package com.gamesup.common;

/**
 * Base class for "conflicts with the current state" errors (e.g. duplicate value),
 * mapped to 409 by GlobalExceptionHandler.
 */
public abstract class ResourceConflictException extends RuntimeException {

    protected ResourceConflictException(String message) {
        super(message);
    }
}
