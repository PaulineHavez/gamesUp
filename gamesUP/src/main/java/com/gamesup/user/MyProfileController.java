package com.gamesup.user;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UserResponse;

import jakarta.validation.Valid;

/**
 * Profile of the signed-in user. The user is the subject of the access token (their id),
 * never an id sent by the client.
 */
@RestController
@RequestMapping("/api/me")
public class MyProfileController {

    private final UserService userService;

    public MyProfileController(UserService userService) {
        this.userService = userService;
    }

    /** Returns the profile of the signed-in user. */
    @GetMapping
    public ResponseEntity<UserResponse> get(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(userService.getById(jwt.getSubject()));
    }

    /** Changes the profile of the signed-in user; the role is not part of it. */
    @PutMapping
    public ResponseEntity<UserResponse> update(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateUserRequest request) {
        return ResponseEntity.ok(userService.update(jwt.getSubject(), request));
    }

    /** Closes the account of the signed-in user: their personal data is anonymized, like DELETE /api/users/{id}. */
    @DeleteMapping
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt) {
        userService.anonymize(jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
