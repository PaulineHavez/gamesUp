package com.gamesup.user;

import org.springframework.stereotype.Component;

import com.gamesup.user.dto.CreateUserRequest;
import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UserResponse;

@Component
public class UserMapper {

    public User toEntity(CreateUserRequest request) {
        User user = new User();
        user.setLastName(request.lastName());
        user.setFirstName(request.firstName());
        user.setEmail(request.email());
        user.setRole(request.role() != null ? request.role() : Role.CLIENT);
        user.setPhone(request.phone());
        return user;
    }

    /**
     * Copies the non-null fields of a partial update onto the entity.
     * Email uniqueness and password are handled by UserService.
     */
    public void updateEntity(User user, UpdateUserRequest request) {
        if (request.lastName() != null) {
            user.setLastName(request.lastName());
        }
        if (request.firstName() != null) {
            user.setFirstName(request.firstName());
        }
        if (request.email() != null) {
            user.setEmail(request.email());
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.phone() != null) {
            user.setPhone(request.phone());
        }
    }

    public UserResponse toResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getLastName(),
                user.getFirstName(),
                user.getEmail(),
                user.getRole(),
                user.getPhone(),
                user.getCreatedAt(),
                user.getUpdatedAt());
    }
}
