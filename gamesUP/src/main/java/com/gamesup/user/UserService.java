package com.gamesup.user;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.user.dto.CreateUserRequest;
import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UpdateUserRoleRequest;
import com.gamesup.user.dto.UserResponse;
import com.gamesup.user.exception.EmailAlreadyUsedException;
import com.gamesup.user.exception.UserNotFoundException;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(UserRepository userRepository, UserMapper userMapper, PasswordEncoder passwordEncoder,
            ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        ensureEmailAvailable(request.email());
        User user = userMapper.toEntity(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        // Flush now: Hibernate fills @CreationTimestamp/@UpdateTimestamp at flush time,
        // so a plain save() would return null createdAt/updatedAt in the response
        return userMapper.toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public UserResponse getById(String id) {
        return userMapper.toResponse(findUserOrThrow(id));
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> getAll(Pageable pageable) {
        return userRepository.findAll(pageable).map(userMapper::toResponse);
    }

    @Transactional
    public UserResponse update(String id, UpdateUserRequest request) {
        User user = findUserOrThrow(id);

        if (request.email() != null && !request.email().equals(user.getEmail())) {
            ensureEmailAvailable(request.email());
        }
        if (request.password() != null) {
            user.setPassword(passwordEncoder.encode(request.password()));
            // End the user's sessions: a stolen refresh token must not survive a password change
            eventPublisher.publishEvent(new UserCredentialsChangedEvent(user.getId()));
        }
        userMapper.updateEntity(user, request);

        // Managed entity: dirty checking writes the changes. Flush now because @UpdateTimestamp
        // is only refreshed at flush time, otherwise the response would show the previous updatedAt
        userRepository.flush();
        return userMapper.toResponse(user);
    }

    /** Gives the user a new role; it is in their access token from their next login or refresh. */
    @Transactional
    public UserResponse changeRole(String id, UpdateUserRoleRequest request) {
        User user = findUserOrThrow(id);
        user.setRole(request.role());
        // Flush now: @UpdateTimestamp is only refreshed at flush time
        userRepository.flush();
        return userMapper.toResponse(user);
    }

    /**
     * A user is never deleted, only anonymized: their purchases must be kept
     * (order history), and purchases.user_id has no ON DELETE CASCADE.
     */
    @Transactional
    public void anonymize(String id) {
        User user = findUserOrThrow(id);
        // Replace the password with a hashed random value: the account can no longer log in
        user.anonymize(passwordEncoder.encode(UUID.randomUUID().toString()));
        // End the user's sessions: the anonymized account must not keep a valid refresh token
        eventPublisher.publishEvent(new UserCredentialsChangedEvent(user.getId()));
        // Managed entity: dirty checking writes the changes at commit
    }

    private void ensureEmailAvailable(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }
    }

    /** Loads the entity for other services (e.g. PurchaseService); never returned by the API. */
    @Transactional(readOnly = true)
    public User findUserOrThrow(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }
}
