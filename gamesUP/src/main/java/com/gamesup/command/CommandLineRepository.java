package com.gamesup.command;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandLineRepository extends JpaRepository<CommandLine, String> {

    List<CommandLine> findByCommandId(String commandId);

    /** True when the edition is ordered in at least one command: it must then be kept. */
    boolean existsByEditionId(String editionId);

    /** True when one of the game's editions is ordered in at least one command. */
    boolean existsByEditionGameId(String gameId);
}
