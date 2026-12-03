package com.gamesup.publisher.exception;

import com.gamesup.common.ResourceConflictException;

public class PublisherNameAlreadyUsedException extends ResourceConflictException {

    public PublisherNameAlreadyUsedException(String name) {
        super("Publisher name already in use: " + name);
    }
}
