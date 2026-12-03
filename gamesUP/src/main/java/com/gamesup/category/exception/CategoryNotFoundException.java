package com.gamesup.category.exception;

import com.gamesup.common.ResourceNotFoundException;

public class CategoryNotFoundException extends ResourceNotFoundException {

    public CategoryNotFoundException(String id) {
        super("Category not found: " + id);
    }
}
