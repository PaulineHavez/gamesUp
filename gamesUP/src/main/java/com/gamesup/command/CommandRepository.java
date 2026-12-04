package com.gamesup.command;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandRepository extends JpaRepository<Command, String> {

    Page<Command> findByUserId(String userId, Pageable pageable);

    /** Finds the command only if it belongs to the user: the ownership check is part of the query. */
    Optional<Command> findByIdAndUserId(String id, String userId);
}
