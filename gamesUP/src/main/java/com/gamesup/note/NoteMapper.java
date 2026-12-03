package com.gamesup.note;

import org.springframework.stereotype.Component;

import com.gamesup.game.Game;
import com.gamesup.note.dto.CreateNoteRequest;
import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;
import com.gamesup.user.User;

@Component
public class NoteMapper {

    /** The user and game are loaded by NoteService. */
    public Note toEntity(CreateNoteRequest request, User user, Game game) {
        return new Note(null, request.content(), user, game, null, null);
    }

    public void updateEntity(Note note, UpdateNoteRequest request) {
        note.setContent(request.content());
    }

    /** Only reads the ids of the lazy relations: no extra query. */
    public NoteResponse toResponse(Note note) {
        return new NoteResponse(
                note.getId(),
                note.getContent(),
                note.getUser().getId(),
                note.getGame().getId(),
                note.getCreatedAt(),
                note.getUpdatedAt());
    }
}
