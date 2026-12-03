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

    @Transactional
    public NoteResponse create(String gameId, CreateNoteRequest request) {
        Game game = gameService.findGameOrThrow(gameId);
        User user = userService.findUserOrThrow(request.userId());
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

    @Transactional
    public NoteResponse update(String id, UpdateNoteRequest request) {
        Note note = findNoteOrThrow(id);
        noteMapper.updateEntity(note, request);
        // Managed entity: dirty checking writes the changes, flush so updatedAt is in the response
        noteRepository.flush();
        return noteMapper.toResponse(note);
    }

    @Transactional
    public void delete(String id) {
        noteRepository.delete(findNoteOrThrow(id));
    }

    private Note findNoteOrThrow(String id) {
        return noteRepository.findById(id)
                .orElseThrow(() -> new NoteNotFoundException(id));
    }
}
