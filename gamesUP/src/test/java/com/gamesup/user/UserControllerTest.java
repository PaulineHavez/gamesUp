package com.gamesup.user;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_FIRST_NAME;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.USER_LAST_NAME;
import static com.gamesup.common.TestDataFactory.USER_PASSWORD;
import static com.gamesup.common.TestDataFactory.USER_PHONE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.gamesup.common.CurrentHttpRequest;
import com.gamesup.user.dto.CreateUserRequest;
import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UpdateUserRoleRequest;
import com.gamesup.user.dto.UserResponse;
import com.gamesup.user.exception.EmailAlreadyUsedException;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    private static final UserResponse USER_RESPONSE = new UserResponse(USER_ID, USER_LAST_NAME, USER_FIRST_NAME,
            USER_EMAIL, Role.CLIENT, USER_PHONE, FIXED_DATE, FIXED_DATE);

    @Mock
    private UserService userService;

    @InjectMocks
    private UserController userController;

    @AfterEach
    void tearDown() {
        CurrentHttpRequest.clear();
    }

    /** Builds a valid sign-up request. */
    private static CreateUserRequest createUserRequest() {
        return new CreateUserRequest(USER_LAST_NAME, USER_FIRST_NAME, USER_EMAIL, USER_PASSWORD, USER_PHONE);
    }

    // ---------- create ----------

    @Test
    void create_shouldReturn201WithLocation_whenEmailIsAvailable() {
        // Arrange
        CurrentHttpRequest.set("POST", "/api/users");
        CreateUserRequest request = createUserRequest();
        when(userService.create(request)).thenReturn(USER_RESPONSE);

        // Act
        ResponseEntity<UserResponse> response = userController.create(request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("http://localhost/api/users/" + USER_ID));
        assertThat(response.getBody()).isEqualTo(USER_RESPONSE);
    }

    @Test
    void create_shouldThrowException_whenEmailIsAlreadyUsed() {
        // Arrange
        CreateUserRequest request = createUserRequest();
        when(userService.create(request)).thenThrow(new EmailAlreadyUsedException(USER_EMAIL));

        // Act & Assert
        assertThatThrownBy(() -> userController.create(request))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturn200WithUser_whenUserExists() {
        // Arrange
        when(userService.getById(USER_ID)).thenReturn(USER_RESPONSE);

        // Act
        ResponseEntity<UserResponse> response = userController.getById(USER_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(USER_RESPONSE);
    }

    @Test
    void getById_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        when(userService.getById(USER_ID)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> userController.getById(USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturn200WithPage() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        Page<UserResponse> page = new PageImpl<>(List.of(USER_RESPONSE), pageable, 1);
        when(userService.getAll(pageable)).thenReturn(page);

        // Act
        ResponseEntity<Page<UserResponse>> response = userController.getAll(pageable);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(page);
    }

    // ---------- update ----------

    @Test
    void update_shouldReturn200WithUser_whenUserExists() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, null, null, "0611111111");
        when(userService.update(USER_ID, request)).thenReturn(USER_RESPONSE);

        // Act
        ResponseEntity<UserResponse> response = userController.update(USER_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(USER_RESPONSE);
    }

    @Test
    void update_shouldThrowException_whenNewEmailIsAlreadyUsed() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, "taken@gamesup.com", null, null);
        when(userService.update(USER_ID, request)).thenThrow(new EmailAlreadyUsedException("taken@gamesup.com"));

        // Act & Assert
        assertThatThrownBy(() -> userController.update(USER_ID, request))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    // ---------- changeRole ----------

    @Test
    void changeRole_shouldReturn200WithUser_whenUserExists() {
        // Arrange
        UpdateUserRoleRequest request = new UpdateUserRoleRequest(Role.ADMIN);
        UserResponse adminResponse = new UserResponse(USER_ID, USER_LAST_NAME, USER_FIRST_NAME, USER_EMAIL,
                Role.ADMIN, USER_PHONE, FIXED_DATE, FIXED_DATE);
        when(userService.changeRole(USER_ID, request)).thenReturn(adminResponse);

        // Act
        ResponseEntity<UserResponse> response = userController.changeRole(USER_ID, request);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(adminResponse);
    }

    @Test
    void changeRole_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        UpdateUserRoleRequest request = new UpdateUserRoleRequest(Role.ADMIN);
        when(userService.changeRole(USER_ID, request)).thenThrow(new UserNotFoundException(USER_ID));

        // Act & Assert
        assertThatThrownBy(() -> userController.changeRole(USER_ID, request))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldAnonymizeUserAndReturn204_whenUserExists() {
        // Act
        ResponseEntity<Void> response = userController.delete(USER_ID);

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(userService).anonymize(USER_ID);
    }

    @Test
    void delete_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        doThrow(new UserNotFoundException(USER_ID)).when(userService).anonymize(USER_ID);

        // Act & Assert
        assertThatThrownBy(() -> userController.delete(USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }
}
