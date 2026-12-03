package com.gamesup.note.exception;

import com.gamesup.common.ResourceNotFoundException;

public class NoteNotFoundException extends ResourceNotFoundException {

    public NoteNotFoundException(String id) {
        super("Note not found: " + id);
    }
}
