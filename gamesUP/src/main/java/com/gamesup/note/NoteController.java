package com.gamesup.note;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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

/**
 * Public reading of the notes, review of a game by a signed-in user, and moderation
 * of any note by an admin (see SecurityConfiguration). A user changes their own notes with MyNoteController.
 */
@RestController
@RequestMapping("/api")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    /** Saves the review of the signed-in user: the author is the subject of the access token. */
    @PostMapping("/games/{gameId}/notes")
    public ResponseEntity<NoteResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable String gameId,
            @Valid @RequestBody CreateNoteRequest request) {
        NoteResponse response = noteService.create(gameId, jwt.getSubject(), request);
        // The created note is then addressed by /api/notes/{id}
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/notes/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    /** Returns the notes of a game (public). */
    @GetMapping("/games/{gameId}/notes")
    public ResponseEntity<Page<NoteResponse>> getByGame(@PathVariable String gameId, Pageable pageable) {
        return ResponseEntity.ok(noteService.getByGame(gameId, pageable));
    }

    /** Returns the notes written by a user (public). */
    @GetMapping("/users/{userId}/notes")
    public ResponseEntity<Page<NoteResponse>> getByUser(@PathVariable String userId, Pageable pageable) {
        return ResponseEntity.ok(noteService.getByUser(userId, pageable));
    }

    /** Returns one note (public). */
    @GetMapping("/notes/{id}")
    public ResponseEntity<NoteResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(noteService.getById(id));
    }

    /** Changes the content of any note (moderation, admin only). */
    @PutMapping("/notes/{id}")
    public ResponseEntity<NoteResponse> update(@PathVariable String id,
            @Valid @RequestBody UpdateNoteRequest request) {
        return ResponseEntity.ok(noteService.update(id, request));
    }

    /** Deletes any note (moderation, admin only). */
    @DeleteMapping("/notes/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        noteService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
