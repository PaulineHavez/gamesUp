package com.gamesup.note;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.game.Game;
import com.gamesup.game.GameService;
import com.gamesup.note.dto.CreateNoteRequest;
import com.gamesup.note.dto.NoteResponse;
import com.gamesup.note.dto.UpdateNoteRequest;
import com.gamesup.note.exception.NoteNotFoundException;
import com.gamesup.user.User;
import com.gamesup.user.UserService;

/**
 * Reviews of the games. Anyone reads them; an author changes only their own notes
 * (the methods that take an authorId), an admin moderates any note (update, delete).
 */
@Service
public class NoteService {

    private final NoteRepository noteRepository;
    private final NoteMapper noteMapper;
    private final UserService userService;
    private final GameService gameService;

    public NoteService(NoteRepository noteRepository, NoteMapper noteMapper,
            UserService userService, GameService gameService) {
        this.noteRepository = noteRepository;
        this.noteMapper = noteMapper;
        this.userService = userService;
        this.gameService = gameService;
    }

    /** Saves the review of the author about the game. */
    @Transactional
    public NoteResponse create(String gameId, String authorId, CreateNoteRequest request) {
        Game game = gameService.findGameOrThrow(gameId);
        User user = userService.findUserOrThrow(authorId);
        Note note = noteMapper.toEntity(request, user, game);
        // Flush now so that @CreationTimestamp/@UpdateTimestamp are filled in the response
        return noteMapper.toResponse(noteRepository.saveAndFlush(note));
    }

    @Transactional(readOnly = true)
    public NoteResponse getById(String id) {
        return noteMapper.toResponse(findNoteOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<NoteResponse> getByGame(String gameId, Pageable pageable) {
        gameService.findGameOrThrow(gameId);
        return noteRepository.findByGameId(gameId, pageable).map(noteMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<NoteResponse> getByUser(String userId, Pageable pageable) {
        userService.findUserOrThrow(userId);
        return noteRepository.findByUserId(userId, pageable).map(noteMapper::toResponse);
    }

    /** Changes the content of any note (moderation by an admin). */
    @Transactional
    public NoteResponse update(String id, UpdateNoteRequest request) {
        return applyUpdate(findNoteOrThrow(id), request);
    }

    /**
     * Changes the content of a note written by the author.
     *
     * @throws NoteNotFoundException if the note does not exist or was written by another user
     */
    @Transactional
    public NoteResponse updateOwn(String authorId, String noteId, UpdateNoteRequest request) {
        return applyUpdate(findOwnedNoteOrThrow(authorId, noteId), request);
    }

    /** Deletes any note (moderation by an admin). */
    @Transactional
    public void delete(String id) {
        noteRepository.delete(findNoteOrThrow(id));
    }

    /**
     * Deletes a note written by the author.
     *
     * @throws NoteNotFoundException if the note does not exist or was written by another user
     */
    @Transactional
    public void deleteOwn(String authorId, String noteId) {
        noteRepository.delete(findOwnedNoteOrThrow(authorId, noteId));
    }

    /** Copies the new content into the loaded note and returns it with its new updatedAt. */
    private NoteResponse applyUpdate(Note note, UpdateNoteRequest request) {
        noteMapper.updateEntity(note, request);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        noteRepository.flush();
        return noteMapper.toResponse(note);
    }

    private Note findNoteOrThrow(String id) {
        return noteRepository.findById(id)
                .orElseThrow(() -> new NoteNotFoundException(id));
    }

    /** Loads the note only if the user wrote it. */
    private Note findOwnedNoteOrThrow(String authorId, String noteId) {
        return noteRepository.findByIdAndUserId(noteId, authorId)
                // Throw "not found" rather than "forbidden": do not reveal that the note exists
                .orElseThrow(() -> new NoteNotFoundException(noteId));
    }
}
