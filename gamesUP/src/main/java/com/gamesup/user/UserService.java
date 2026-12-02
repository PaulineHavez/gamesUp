package com.gamesup.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.user.dto.CreateUserRequest;
import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UserResponse;
import com.gamesup.user.exception.EmailAlreadyUsedException;
import com.gamesup.user.exception.UserNotFoundException;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        ensureEmailAvailable(request.email());
        User user = userMapper.toEntity(request);
        // TODO: hash password when Spring Security will be used
        user.setPassword(request.password());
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
            // TODO: hash password when Spring Security will be used
            user.setPassword(request.password());
        }
        userMapper.updateEntity(user, request);

        // Flush now: @UpdateTimestamp is only refreshed at flush time,
        // otherwise the response would contain the previous updatedAt
        return userMapper.toResponse(userRepository.saveAndFlush(user));
    }

    @Transactional
    public void delete(String id) {
        userRepository.delete(findUserOrThrow(id));
    }

    private void ensureEmailAvailable(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }
    }

    private User findUserOrThrow(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }
}
