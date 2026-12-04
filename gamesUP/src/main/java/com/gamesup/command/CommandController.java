package com.gamesup.command;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gamesup.command.dto.CommandResponse;
import com.gamesup.command.dto.UpdateCommandStatusRequest;

import jakarta.validation.Valid;

/**
 * Admin view of all the commands (admin only, see SecurityConfiguration).
 * A user creates and changes their own commands with MyCommandController.
 * No DELETE on commands: the order history is kept (use archived).
 */
@RestController
@RequestMapping("/api")
public class CommandController {

    private final CommandService commandService;

    public CommandController(CommandService commandService) {
        this.commandService = commandService;
    }

    /** Returns any command. */
    @GetMapping("/commands/{id}")
    public ResponseEntity<CommandResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(commandService.getById(id));
    }

    /** Returns all the commands, one page at a time. */
    @GetMapping("/commands")
    public ResponseEntity<Page<CommandResponse>> getAll(Pageable pageable) {
        return ResponseEntity.ok(commandService.getAll(pageable));
    }

    /** Returns the commands of the given user. */
    @GetMapping("/users/{userId}/commands")
    public ResponseEntity<Page<CommandResponse>> getByUser(@PathVariable String userId, Pageable pageable) {
        return ResponseEntity.ok(commandService.getByUser(userId, pageable));
    }

    /** Pays, delivers and/or archives the command (fields set to true). */
    @PatchMapping("/commands/{id}")
    public ResponseEntity<CommandResponse> updateStatus(@PathVariable String id,
            @Valid @RequestBody UpdateCommandStatusRequest request) {
        return ResponseEntity.ok(commandService.updateStatus(id, request));
    }
}
