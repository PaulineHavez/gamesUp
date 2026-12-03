package com.gamesup.author;

import java.net.URI;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.gamesup.author.dto.AuthorResponse;
import com.gamesup.author.dto.CreateAuthorRequest;
import com.gamesup.author.dto.UpdateAuthorRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class AuthorController {

    private final AuthorService authorService;

    public AuthorController(AuthorService authorService) {
        this.authorService = authorService;
    }

    @PostMapping("/authors")
    public ResponseEntity<AuthorResponse> create(@Valid @RequestBody CreateAuthorRequest request) {
        AuthorResponse response = authorService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/authors/{id}")
    public ResponseEntity<AuthorResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(authorService.getById(id));
    }

    @GetMapping("/authors")
    public ResponseEntity<Page<AuthorResponse>> getAll(Pageable pageable) {
        return ResponseEntity.ok(authorService.getAll(pageable));
    }

    @GetMapping("/games/{gameId}/authors")
    public ResponseEntity<List<AuthorResponse>> getByGame(@PathVariable String gameId) {
        return ResponseEntity.ok(authorService.getByGame(gameId));
    }

    @PutMapping("/authors/{id}")
    public ResponseEntity<AuthorResponse> update(@PathVariable String id,
            @Valid @RequestBody UpdateAuthorRequest request) {
        return ResponseEntity.ok(authorService.update(id, request));
    }

    @DeleteMapping("/authors/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        authorService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Links a game to the author (idempotent PUT: no body, 204). */
    @PutMapping("/authors/{authorId}/games/{gameId}")
    public ResponseEntity<Void> addGame(@PathVariable String authorId, @PathVariable String gameId) {
        authorService.addGame(authorId, gameId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/authors/{authorId}/games/{gameId}")
    public ResponseEntity<Void> removeGame(@PathVariable String authorId, @PathVariable String gameId) {
        authorService.removeGame(authorId, gameId);
        return ResponseEntity.noContent().build();
    }
}
