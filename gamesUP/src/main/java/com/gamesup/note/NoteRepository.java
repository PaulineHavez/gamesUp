package com.gamesup.note;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteRepository extends JpaRepository<Note, String> {

    Page<Note> findByGameId(String gameId, Pageable pageable);

    Page<Note> findByUserId(String userId, Pageable pageable);

    /** Finds the note only if the user wrote it: the ownership check is part of the query. */
    Optional<Note> findByIdAndUserId(String id, String userId);
}
