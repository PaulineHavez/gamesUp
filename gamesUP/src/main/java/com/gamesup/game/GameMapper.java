package com.gamesup.game;

import org.springframework.stereotype.Component;

import com.gamesup.category.Category;
import com.gamesup.game.dto.CreateGameRequest;
import com.gamesup.game.dto.GameResponse;
import com.gamesup.game.dto.UpdateGameRequest;

@Component
public class GameMapper {

    /** The category is loaded by GameService from request.categoryId(). */
    public Game toEntity(CreateGameRequest request, Category category) {
        return new Game(null, request.name(), category, null, null);
    }

    /**
     * Copies the non-null fields of a partial update onto the entity.
     *
     * @param category the new category, or null to keep the current one
     */
    public void updateEntity(Game game, UpdateGameRequest request, Category category) {
        if (request.name() != null) {
            game.setName(request.name());
        }
        if (category != null) {
            game.setCategory(category);
        }
    }

    /** Reads the lazy category: call it inside a transaction. */
    public GameResponse toResponse(Game game) {
        return new GameResponse(
                game.getId(),
                game.getName(),
                game.getCategory().getId(),
                game.getCategory().getName(),
                game.getCreatedAt(),
                game.getUpdatedAt());
    }
}
