package com.gamesup.author;

import java.util.List;

import org.springframework.stereotype.Component;

import com.gamesup.author.dto.AuthorResponse;
import com.gamesup.author.dto.CreateAuthorRequest;
import com.gamesup.author.dto.UpdateAuthorRequest;
import com.gamesup.game.Game;

@Component
public class AuthorMapper {

    public Author toEntity(CreateAuthorRequest request) {
        return new Author(null, request.name(), null, null);
    }

    public void updateEntity(Author author, UpdateAuthorRequest request) {
        author.setName(request.name());
    }

    /**
     * Reads the lazy games collection: call it inside a transaction.
     * In a page, the collections are loaded in batches (default_batch_fetch_size), not one query each.
     */
    public AuthorResponse toResponse(Author author) {
        List<String> gameIds = author.getGames().stream()
                .map(Game::getId)
                .sorted()
                .toList();
        return new AuthorResponse(
                author.getId(),
                author.getName(),
                gameIds,
                author.getCreatedAt(),
                author.getUpdatedAt());
    }
}
