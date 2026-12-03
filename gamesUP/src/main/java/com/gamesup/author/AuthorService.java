package com.gamesup.author;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.author.dto.AuthorResponse;
import com.gamesup.author.dto.CreateAuthorRequest;
import com.gamesup.author.dto.UpdateAuthorRequest;
import com.gamesup.author.exception.AuthorNotFoundException;
import com.gamesup.game.Game;
import com.gamesup.game.GameService;

@Service
public class AuthorService {

    private final AuthorRepository authorRepository;
    private final AuthorMapper authorMapper;
    private final GameService gameService;

    public AuthorService(AuthorRepository authorRepository, AuthorMapper authorMapper, GameService gameService) {
        this.authorRepository = authorRepository;
        this.authorMapper = authorMapper;
        this.gameService = gameService;
    }

    @Transactional
    public AuthorResponse create(CreateAuthorRequest request) {
        Author author = authorMapper.toEntity(request);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return authorMapper.toResponse(authorRepository.saveAndFlush(author));
    }

    @Transactional(readOnly = true)
    public AuthorResponse getById(String id) {
        return authorMapper.toResponse(findAuthorOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<AuthorResponse> getAll(Pageable pageable) {
        return authorRepository.findAll(pageable).map(authorMapper::toResponse);
    }

    /** Not paginated: a game only has a few authors. */
    @Transactional(readOnly = true)
    public List<AuthorResponse> getByGame(String gameId) {
        gameService.findGameOrThrow(gameId);
        return authorRepository.findByGamesId(gameId).stream()
                .map(authorMapper::toResponse)
                .toList();
    }

    @Transactional
    public AuthorResponse update(String id, UpdateAuthorRequest request) {
        Author author = findAuthorOrThrow(id);
        authorMapper.updateEntity(author, request);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        authorRepository.flush();
        return authorMapper.toResponse(author);
    }

    /** Its links to games are removed by the database (ON DELETE CASCADE); the games are kept. */
    @Transactional
    public void delete(String id) {
        authorRepository.delete(findAuthorOrThrow(id));
    }

    /** Idempotent: linking a game twice has no effect (Author#games is a Set). */
    @Transactional
    public void addGame(String authorId, String gameId) {
        Author author = findAuthorOrThrow(authorId);
        Game game = gameService.findGameOrThrow(gameId);
        author.addGame(game);
    }

    /** Idempotent: removing a game that is not linked has no effect. */
    @Transactional
    public void removeGame(String authorId, String gameId) {
        Author author = findAuthorOrThrow(authorId);
        Game game = gameService.findGameOrThrow(gameId);
        author.removeGame(game);
    }

    private Author findAuthorOrThrow(String id) {
        return authorRepository.findById(id)
                .orElseThrow(() -> new AuthorNotFoundException(id));
    }
}
