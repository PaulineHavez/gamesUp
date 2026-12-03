package com.gamesup.note;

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

import com.gamesup.note.dto.CreateNoteRequest;
import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @PostMapping("/games/{gameId}/notes")
    public ResponseEntity<NoteResponse> create(@PathVariable String gameId,
            @Valid @RequestBody CreateNoteRequest request) {
        NoteResponse response = noteService.create(gameId, request);
        // The created note is then addressed by /api/notes/{id}
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/notes/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/games/{gameId}/notes")
    public ResponseEntity<Page<NoteResponse>> getByGame(@PathVariable String gameId, Pageable pageable) {
        return ResponseEntity.ok(noteService.getByGame(gameId, pageable));
    }

    @GetMapping("/users/{userId}/notes")
    public ResponseEntity<Page<NoteResponse>> getByUser(@PathVariable String userId, Pageable pageable) {
        return ResponseEntity.ok(noteService.getByUser(userId, pageable));
    }

    @GetMapping("/notes/{id}")
    public ResponseEntity<NoteResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(noteService.getById(id));
    }

    @PutMapping("/notes/{id}")
    public ResponseEntity<NoteResponse> update(@PathVariable String id,
            @Valid @RequestBody UpdateNoteRequest request) {
        return ResponseEntity.ok(noteService.update(id, request));
    }

    @DeleteMapping("/notes/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        noteService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
