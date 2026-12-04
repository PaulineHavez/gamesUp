package com.gamesup.command;

import java.net.URI;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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

import jakarta.validation.Valid;

/**
 * Commands of the signed-in user. The user is the subject of the access token (their id),
 * never an id sent by the client: the command of another user answers 404.
 */
@RestController
@RequestMapping("/api/me/commands")
public class MyCommandController {

    private final CommandService commandService;

    public MyCommandController(CommandService commandService) {
        this.commandService = commandService;
    }

    /** Creates a command for the signed-in user. */
    @PostMapping
    public ResponseEntity<CommandResponse> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateCommandRequest request) {
        CommandResponse response = commandService.create(jwt.getSubject(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    /** Returns the commands of the signed-in user, one page at a time. */
    @GetMapping
    public ResponseEntity<Page<CommandResponse>> getAll(@AuthenticationPrincipal Jwt jwt, Pageable pageable) {
        return ResponseEntity.ok(commandService.getByUser(jwt.getSubject(), pageable));
    }

    /** Returns one command of the signed-in user. */
    @GetMapping("/{id}")
    public ResponseEntity<CommandResponse> getById(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return ResponseEntity.ok(commandService.getByIdForUser(jwt.getSubject(), id));
    }

    /** Adds a line to an unpaid command of the signed-in user. */
    @PostMapping("/{commandId}/lines")
    public ResponseEntity<CommandLineResponse> addLine(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String commandId, @Valid @RequestBody CommandLineRequest request) {
        CommandLineResponse response = commandService.addLine(jwt.getSubject(), commandId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{lineId}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    /** Returns one line of a command of the signed-in user. */
    @GetMapping("/{commandId}/lines/{lineId}")
    public ResponseEntity<CommandLineResponse> getLine(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String commandId, @PathVariable String lineId) {
        return ResponseEntity.ok(commandService.getLine(jwt.getSubject(), commandId, lineId));
    }

    /** Changes the quantity of a line of an unpaid command of the signed-in user. */
    @PutMapping("/{commandId}/lines/{lineId}")
    public ResponseEntity<CommandLineResponse> changeLineQuantity(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String commandId, @PathVariable String lineId,
            @Valid @RequestBody UpdateCommandLineRequest request) {
        return ResponseEntity.ok(commandService.changeLineQuantity(jwt.getSubject(), commandId, lineId, request));
    }

    /** Removes a line from an unpaid command of the signed-in user. */
    @DeleteMapping("/{commandId}/lines/{lineId}")
    public ResponseEntity<Void> removeLine(@AuthenticationPrincipal Jwt jwt,
            @PathVariable String commandId, @PathVariable String lineId) {
        commandService.removeLine(jwt.getSubject(), commandId, lineId);
        return ResponseEntity.noContent().build();
    }
}
