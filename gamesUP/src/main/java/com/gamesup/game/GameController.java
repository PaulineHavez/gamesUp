package com.gamesup.game;

import java.net.URI;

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

import com.gamesup.game.dto.CreateGameRequest;
import com.gamesup.game.dto.GameResponse;
import com.gamesup.game.dto.UpdateGameRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @PostMapping("/games")
    public ResponseEntity<GameResponse> create(@Valid @RequestBody CreateGameRequest request) {
        GameResponse response = gameService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/games/{id}")
    public ResponseEntity<GameResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(gameService.getById(id));
    }

    @GetMapping("/games")
    public ResponseEntity<Page<GameResponse>> getAll(Pageable pageable) {
        return ResponseEntity.ok(gameService.getAll(pageable));
    }

    @GetMapping("/categories/{categoryId}/games")
    public ResponseEntity<Page<GameResponse>> getByCategory(@PathVariable String categoryId, Pageable pageable) {
        return ResponseEntity.ok(gameService.getByCategory(categoryId, pageable));
    }

    @PutMapping("/games/{id}")
    public ResponseEntity<GameResponse> update(@PathVariable String id,
            @Valid @RequestBody UpdateGameRequest request) {
        return ResponseEntity.ok(gameService.update(id, request));
    }

    @DeleteMapping("/games/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        gameService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
