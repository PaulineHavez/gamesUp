package com.gamesup.category.exception;

import com.gamesup.common.BusinessRuleException;

public class CategoryHasGamesException extends BusinessRuleException {

    public CategoryHasGamesException(String id) {
        super("Category " + id + " still has games: move or delete them first");
    }
}
