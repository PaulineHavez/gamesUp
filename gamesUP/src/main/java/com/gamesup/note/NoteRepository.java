package com.gamesup.note;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteRepository extends JpaRepository<Note, String> {

    Page<Note> findByGameId(String gameId, Pageable pageable);

    Page<Note> findByUserId(String userId, Pageable pageable);
}
