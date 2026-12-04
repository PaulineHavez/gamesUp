package com.gamesup.note;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;

import jakarta.validation.Valid;

/**
 * Notes written by the signed-in user. The user is the subject of the access token (their id),
 * never an id sent by the client: the note of another user answers 404.
 */
@RestController
@RequestMapping("/api/me/notes")
public class MyNoteController {

    private final NoteService noteService;

    public MyNoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    /** Returns the notes of the signed-in user, one page at a time. */
    @GetMapping
    public ResponseEntity<Page<NoteResponse>> getAll(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        return ResponseEntity.ok(noteService.getByUser(jwt.getSubject(), pageable));
    }

    /** Changes the content of a note of the signed-in user. */
    @PutMapping("/{id}")
    public ResponseEntity<NoteResponse> update(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
            @Valid @RequestBody UpdateNoteRequest request) {
        return ResponseEntity.ok(noteService.updateOwn(jwt.getSubject(), id, request));
    }

    /** Deletes a note of the signed-in user. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        noteService.deleteOwn(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }
}
