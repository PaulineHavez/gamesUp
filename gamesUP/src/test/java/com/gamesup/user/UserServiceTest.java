package com.gamesup.user;

import static com.gamesup.common.TestDataFactory.FIXED_DATE;
import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_ID;
import static com.gamesup.common.TestDataFactory.USER_PASSWORD;
import static com.gamesup.common.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.gamesup.user.dto.CreateUserRequest;
import com.gamesup.user.dto.UpdateUserRequest;
import com.gamesup.user.dto.UpdateUserRoleRequest;
import com.gamesup.user.dto.UserResponse;
import com.gamesup.user.exception.EmailAlreadyUsedException;
import com.gamesup.user.exception.UserNotFoundException;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    // Real mapper: it has no dependency, so the tests also check the actual mapping
    private final UserMapper userMapper = new UserMapper();

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, userMapper, passwordEncoder, eventPublisher);
    }

    // ---------- create ----------

    @Test
    void create_shouldSaveUser_whenEmailIsAvailable() {
        // Arrange
        CreateUserRequest request = new CreateUserRequest(
                "Dupont", "Jean", USER_EMAIL, "secret456", "0600000000");
        when(userRepository.existsByEmail(USER_EMAIL)).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(passwordEncoder.encode("secret456")).thenReturn("hashed-secret456");

        // Act
        UserResponse result = userService.create(request);

        // Assert
        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(savedUser.capture());
        assertThat(savedUser.getValue().getPassword()).isEqualTo("hashed-secret456");
        assertThat(savedUser.getValue().getRole()).isEqualTo(Role.CLIENT);
        assertThat(result.lastName()).isEqualTo("Dupont");
        assertThat(result.firstName()).isEqualTo("Jean");
        assertThat(result.email()).isEqualTo(USER_EMAIL);
        assertThat(result.role()).isEqualTo(Role.CLIENT);
        assertThat(result.phone()).isEqualTo("0600000000");
    }

    @Test
    void create_shouldThrowException_whenEmailIsAlreadyUsed() {
        // Arrange
        CreateUserRequest request = new CreateUserRequest(
                "Dupont", "Jean", USER_EMAIL, "secret456", null);
        when(userRepository.existsByEmail(USER_EMAIL)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> userService.create(request))
                .isInstanceOf(EmailAlreadyUsedException.class)
                .hasMessageContaining(USER_EMAIL);
        verify(userRepository, never()).saveAndFlush(any());
    }

    // ---------- getById ----------

    @Test
    void getById_shouldReturnUser_whenUserExists() {
        // Arrange
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(createUser()));

        // Act
        UserResponse result = userService.getById(USER_ID);

        // Assert
        assertThat(result).isEqualTo(new UserResponse(USER_ID, "Dupont", "Jean", USER_EMAIL,
                Role.CLIENT, "0600000000", FIXED_DATE, FIXED_DATE));
    }

    @Test
    void getById_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> userService.getById(USER_ID))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(USER_ID);
    }

    // ---------- getAll ----------

    @Test
    void getAll_shouldReturnPageOfResponses() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(createUser()), pageable, 1));

        // Act
        Page<UserResponse> result = userService.getAll(pageable);

        // Assert
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent()).extracting(UserResponse::id).containsExactly(USER_ID);
        assertThat(result.getContent()).extracting(UserResponse::email).containsExactly(USER_EMAIL);
    }

    @Test
    void getAll_shouldReturnEmptyPage_whenNoUser() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 10);
        when(userRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        // Act
        Page<UserResponse> result = userService.getAll(pageable);

        // Assert
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ---------- update ----------

    @Test
    void update_shouldApplyChanges_whenNewEmailIsAvailable() {
        // Arrange
        String newEmail = "new.email@gamesup.com";
        UpdateUserRequest request = new UpdateUserRequest(
                null, "Updated", newEmail, "newPassword1", null);
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(newEmail)).thenReturn(false);
        when(passwordEncoder.encode("newPassword1")).thenReturn("hashed-newPassword1");

        // Act
        UserResponse result = userService.update(USER_ID, request);

        // Assert
        verify(userRepository).flush();
        assertThat(user.getPassword()).isEqualTo("hashed-newPassword1");
        assertThat(result.firstName()).isEqualTo("Updated");
        assertThat(result.email()).isEqualTo(newEmail);
        assertThat(result.lastName()).isEqualTo("Dupont");
        assertThat(result.phone()).isEqualTo("0600000000");
    }

    @Test
    void update_shouldNotCheckEmail_whenEmailIsUnchanged() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, USER_EMAIL, null, null);
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        // Act
        UserResponse result = userService.update(USER_ID, request);

        // Assert
        verify(userRepository).flush();
        assertThat(result.email()).isEqualTo(USER_EMAIL);
        verify(userRepository, never()).existsByEmail(anyString());
    }

    @Test
    void update_shouldKeepPassword_whenPasswordIsNull() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, null, null, "0611111111");
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        // Act
        UserResponse result = userService.update(USER_ID, request);

        // Assert
        verify(userRepository).flush();
        assertThat(user.getPassword()).isEqualTo(USER_PASSWORD);
        assertThat(result.phone()).isEqualTo("0611111111");
        verify(userRepository, never()).existsByEmail(anyString());
    }

    @Test
    void update_shouldThrowException_whenNewEmailIsAlreadyUsed() {
        // Arrange
        String takenEmail = "taken@gamesup.com";
        UpdateUserRequest request = new UpdateUserRequest(null, "Updated", takenEmail, null, null);
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepository.existsByEmail(takenEmail)).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> userService.update(USER_ID, request))
                .isInstanceOf(EmailAlreadyUsedException.class)
                .hasMessageContaining(takenEmail);
        assertThat(user.getEmail()).isEqualTo(USER_EMAIL);
        assertThat(user.getFirstName()).isEqualTo("Jean");
        verify(userRepository, never()).flush();
    }

    @Test
    void update_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, "Updated", null, null, null);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> userService.update(USER_ID, request))
                .isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void update_shouldEndUserSessions_whenPasswordChanges() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, null, "newPassword1", null);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(createUser()));
        when(passwordEncoder.encode("newPassword1")).thenReturn("hashed-newPassword1");

        // Act
        userService.update(USER_ID, request);

        // Assert
        verify(eventPublisher).publishEvent(new UserCredentialsChangedEvent(USER_ID));
    }

    @Test
    void update_shouldKeepUserSessions_whenPasswordIsUnchanged() {
        // Arrange
        UpdateUserRequest request = new UpdateUserRequest(null, null, null, null, "0611111111");
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(createUser()));

        // Act
        userService.update(USER_ID, request);

        // Assert
        verifyNoInteractions(eventPublisher);
    }

    // ---------- changeRole ----------

    @Test
    void changeRole_shouldGiveNewRole_whenUserExists() {
        // Arrange
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        // Act
        UserResponse result = userService.changeRole(USER_ID, new UpdateUserRoleRequest(Role.ADMIN));

        // Assert
        assertThat(user.getRole()).isEqualTo(Role.ADMIN);
        assertThat(result.role()).isEqualTo(Role.ADMIN);
        assertThat(result.email()).isEqualTo(USER_EMAIL);
    }

    @Test
    void changeRole_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> userService.changeRole(USER_ID, new UpdateUserRoleRequest(Role.ADMIN)))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(USER_ID);
    }

    // ---------- anonymize ----------

    @Test
    void anonymize_shouldReplacePersonalData_whenUserExists() {
        // Arrange
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-random-password");

        // Act
        userService.anonymize(USER_ID);

        // Assert
        assertThat(user.getLastName()).isEqualTo(User.ANONYMIZED_NAME);
        assertThat(user.getFirstName()).isEqualTo(User.ANONYMIZED_NAME);
        assertThat(user.getEmail()).isEqualTo("anonymized-" + USER_ID + "@gamesup.invalid");
        assertThat(user.getPhone()).isNull();
        assertThat(user.getPassword()).isEqualTo("hashed-random-password");
        // The row is kept: purchases and notes still reference it
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    void anonymize_shouldEndUserSessions_whenUserExists() {
        // Arrange
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(createUser()));
        when(passwordEncoder.encode(anyString())).thenReturn("hashed-random-password");

        // Act
        userService.anonymize(USER_ID);

        // Assert
        verify(eventPublisher).publishEvent(new UserCredentialsChangedEvent(USER_ID));
    }

    @Test
    void anonymize_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> userService.anonymize(USER_ID))
                .isInstanceOf(UserNotFoundException.class);
    }

    // ---------- findUserOrThrow ----------

    @Test
    void findUserOrThrow_shouldReturnEntity_whenUserExists() {
        // Arrange
        User user = createUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        // Act
        User result = userService.findUserOrThrow(USER_ID);

        // Assert
        assertThat(result).isSameAs(user);
    }

    @Test
    void findUserOrThrow_shouldThrowException_whenUserDoesNotExist() {
        // Arrange
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> userService.findUserOrThrow(USER_ID))
                .isInstanceOf(UserNotFoundException.class)
                .hasMessageContaining(USER_ID);
    }
}
