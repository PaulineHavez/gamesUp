package com.gamesup.security;

import static com.gamesup.common.TestDataFactory.USER_EMAIL;
import static com.gamesup.common.TestDataFactory.USER_PASSWORD;
import static com.gamesup.common.TestDataFactory.createUser;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import com.gamesup.user.Role;
import com.gamesup.user.User;
import com.gamesup.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class DatabaseUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DatabaseUserDetailsService databaseUserDetailsService;

    // ---------- loadUserByUsername ----------

    @Test
    void loadUserByUsername_shouldReturnEmailHashAndRole_whenEmailExists() {
        // Arrange
        User user = createUser();
        user.setRole(Role.ADMIN);
        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(user));

        // Act
        UserDetails result = databaseUserDetailsService.loadUserByUsername(USER_EMAIL);

        // Assert
        assertThat(result.getUsername()).isEqualTo(USER_EMAIL);
        assertThat(result.getPassword()).isEqualTo(USER_PASSWORD);
        assertThat(result.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void loadUserByUsername_shouldThrowGenericMessage_whenEmailIsUnknown() {
        // Arrange
        when(userRepository.findByEmail("unknown@gamesup.com")).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> databaseUserDetailsService.loadUserByUsername("unknown@gamesup.com"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("Invalid credentials");
    }
}
