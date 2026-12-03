package com.gamesup.game;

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

import com.gamesup.game.dto.CreateEditionRequest;
import com.gamesup.game.dto.EditionResponse;
import com.gamesup.game.dto.UpdateEditionRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class EditionController {

    private final EditionService editionService;

    public EditionController(EditionService editionService) {
        this.editionService = editionService;
    }

    @PostMapping("/games/{gameId}/editions")
    public ResponseEntity<EditionResponse> create(@PathVariable String gameId,
            @Valid @RequestBody CreateEditionRequest request) {
        EditionResponse response = editionService.create(gameId, request);
        // The created edition is then addressed by /api/editions/{id}
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/editions/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/games/{gameId}/editions")
    public ResponseEntity<List<EditionResponse>> getByGame(@PathVariable String gameId) {
        return ResponseEntity.ok(editionService.getByGame(gameId));
    }

    @GetMapping("/publishers/{publisherId}/editions")
    public ResponseEntity<Page<EditionResponse>> getByPublisher(@PathVariable String publisherId,
            Pageable pageable) {
        return ResponseEntity.ok(editionService.getByPublisher(publisherId, pageable));
    }

    @GetMapping("/editions/{id}")
    public ResponseEntity<EditionResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(editionService.getById(id));
    }

    @PutMapping("/editions/{id}")
    public ResponseEntity<EditionResponse> update(@PathVariable String id,
            @Valid @RequestBody UpdateEditionRequest request) {
        return ResponseEntity.ok(editionService.update(id, request));
    }

    @DeleteMapping("/editions/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        editionService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
