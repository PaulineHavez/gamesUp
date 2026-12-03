package com.gamesup.command;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandRepository extends JpaRepository<Command, String> {

    Page<Command> findByUserId(String userId, Pageable pageable);
}
