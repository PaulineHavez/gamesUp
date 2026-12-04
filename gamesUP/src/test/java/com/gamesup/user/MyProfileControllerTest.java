package com.gamesup.user;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_FIRST_NAME;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.USER_LAST_NAME;
import static com.gamesup.common.TestDataFactory.USER_PHONE;
import static com.gamesup.common.TestDataFactory.createJwt;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UserResponse;
import com.gamesup.user.exception.EmailAlreadyUsedException;

@ExtendWith(MockitoExtension.class)
class MyProfileControllerTest {

    private static final UserResponse USER_RESPONSE = new UserResponse(USER_ID, USER_LAST_NAME, USER_FIRST_NAME,
            USER_EMAIL, Role.CLIENT, USER_PHONE, FIXED_DATE, FIXED_DATE);

    @Mock
    private UserService userService;

    @InjectMocks
    private MyProfileController myProfileController;

    // ---------- get ----------

    @Test
    void get_shouldReturn200WithProfileOfTokenUser() {
        // Arrange
        when(userService.getById(USER_ID)).thenReturn(USER_RESPONSE);

        // Act
        ResponseEntity<UserResponse> response = myProfileController.get(createJwt(USER_ID));

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(USER_RESPONSE);
    }

    // ---------- update ----------

    @Test
    void update_shouldChangeProfileOfTokenUser_whenRequestIsValid() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, null, null, "0611111111");
        when(userService.update(USER_ID, request)).thenReturn(USER_RESPONSE);

        // Act
        ResponseEntity<UserResponse> response = myProfileController.update(createJwt(USER_ID), request);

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
        assertThatThrownBy(() -> myProfileController.update(createJwt(USER_ID), request))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    // ---------- delete ----------

    @Test
    void delete_shouldAnonymizeTokenUserAndReturn204() {
        // Act
        ResponseEntity<Void> response = myProfileController.delete(createJwt(USER_ID));

        // Assert
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(userService).anonymize(USER_ID);
    }
}
