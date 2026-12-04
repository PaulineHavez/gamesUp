package com.gamesup.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gamesup.user.User;
import com.gamesup.user.UserRepository;

/**
 * Loads a user by email for the login check (DaoAuthenticationProvider).
 * The email is the username.
 */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** Loads the user by email, with its BCrypt hash and its role as authority (used by Spring Security at login). */
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        User user = userRepository.findByEmail(email)
                // Throw a generic message: never reveal whether the email exists
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));

        return org.springframework.security.core.userdetails.User.withUsername(user.getEmail())
                .password(user.getPassword()) // Already hashed with BCrypt
                .authorities(user.getRole().toAuthority())
                .build();
    }
}
