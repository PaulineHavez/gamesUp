package com.gamesup.publisher.exception;

import com.gamesup.common.BusinessRuleException;

public class PublisherHasEditionsException extends BusinessRuleException {

    public PublisherHasEditionsException(String id) {
        super("Publisher " + id + " still has editions: reassign or delete them first");
    }
}
