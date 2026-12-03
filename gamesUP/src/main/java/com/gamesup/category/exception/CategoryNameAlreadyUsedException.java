package com.gamesup.category.exception;

import com.gamesup.common.ResourceConflictException;

public class CategoryNameAlreadyUsedException extends ResourceConflictException {

    public CategoryNameAlreadyUsedException(String name) {
        super("Category name already in use: " + name);
    }
}
