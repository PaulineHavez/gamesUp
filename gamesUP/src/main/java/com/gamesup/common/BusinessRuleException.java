package com.gamesup.common;

/**
 * Base class for "action not allowed in the current state" errors
 * (e.g. delivering an unpaid purchase, not enough stock), mapped to 409 by GlobalExceptionHandler.
 */
public abstract class BusinessRuleException extends RuntimeException {

    protected BusinessRuleException(String message) {
        super(message);
    }
}
