package com.gamesup.command;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.gamesup.command.dto.CommandLineRequest;
import com.gamesup.command.dto.CommandLineResponse;
import com.gamesup.command.dto.CommandResponse;
import com.gamesup.command.dto.CreateCommandRequest;
import com.gamesup.command.dto.UpdateCommandLineRequest;
import com.gamesup.command.dto.UpdateCommandStatusRequest;

import jakarta.validation.Valid;

/**
 * No DELETE on commands: the order history is kept (use archived).
 */
@RestController
@RequestMapping("/api")
public class CommandController {

    private final CommandService commandService;

    public CommandController(CommandService commandService) {
        this.commandService = commandService;
    }

    @PostMapping("/commands")
    public ResponseEntity<CommandResponse> create(@Valid @RequestBody CreateCommandRequest request) {
        CommandResponse response = commandService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/commands/{id}")
    public ResponseEntity<CommandResponse> getById(@PathVariable String id) {
        return ResponseEntity.ok(commandService.getById(id));
    }

    @GetMapping("/commands")
    public ResponseEntity<Page<CommandResponse>> getAll(Pageable pageable) {
        return ResponseEntity.ok(commandService.getAll(pageable));
    }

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

    @PostMapping("/commands/{commandId}/lines")
    public ResponseEntity<CommandLineResponse> addLine(@PathVariable String commandId,
            @Valid @RequestBody CommandLineRequest request) {
        CommandLineResponse response = commandService.addLine(commandId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{lineId}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/commands/{commandId}/lines/{lineId}")
    public ResponseEntity<CommandLineResponse> getLine(@PathVariable String commandId,
            @PathVariable String lineId) {
        return ResponseEntity.ok(commandService.getLine(commandId, lineId));
    }

    @PutMapping("/commands/{commandId}/lines/{lineId}")
    public ResponseEntity<CommandLineResponse> changeLineQuantity(@PathVariable String commandId,
            @PathVariable String lineId, @Valid @RequestBody UpdateCommandLineRequest request) {
        return ResponseEntity.ok(commandService.changeLineQuantity(commandId, lineId, request));
    }

    @DeleteMapping("/commands/{commandId}/lines/{lineId}")
    public ResponseEntity<Void> removeLine(@PathVariable String commandId, @PathVariable String lineId) {
        commandService.removeLine(commandId, lineId);
        return ResponseEntity.noContent().build();
    }
}
