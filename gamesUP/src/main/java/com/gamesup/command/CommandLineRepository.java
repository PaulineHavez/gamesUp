package com.gamesup.command;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CommandLineRepository extends JpaRepository<CommandLine, String> {

    List<CommandLine> findByCommandId(String commandId);
}
