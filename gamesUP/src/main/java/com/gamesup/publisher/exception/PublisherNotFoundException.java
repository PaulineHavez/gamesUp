package com.gamesup.publisher.exception;

import com.gamesup.common.ResourceNotFoundException;

public class PublisherNotFoundException extends ResourceNotFoundException {

    public PublisherNotFoundException(String id) {
        super("Publisher not found: " + id);
    }
}
