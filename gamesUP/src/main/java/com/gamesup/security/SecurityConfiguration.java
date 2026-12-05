package com.gamesup.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Stateless API secured by JWT access tokens (OAuth2 Resource Server).
 * All the access rules are written here, in one place.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    private static final String ADMIN = "ADMIN";

    /** Catalog resources: anyone can read them, only an admin can add, change or delete them. */
    private static final String[] CATALOG_PATHS = {
            "/api/games/**",
            "/api/editions/**",
            "/api/categories/**",
            "/api/authors/**",
            "/api/publishers/**"
    };

    /** Defines the access rules and the JWT check of every request (used by Spring Security). */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        return http
                // Disable CsrfFilter: safe only because the API is stateless (no session cookie)
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(SecurityConfiguration::configureAccessRules)
                // Check the Bearer token of every request: missing or invalid gives a 401, wrong role a 403
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }

    /** Lists the access rules by URL and role, from the most specific to the most general: the first match wins. */
    private static void configureAccessRules(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rules) {
        rules
                // Open /error: otherwise a failing anonymous request gets a 401 instead of the real error
                .requestMatchers("/error").permitAll()
                // Open the JSON auth endpoints (no httpBasic nor formLogin): refresh and logout use the cookie, not a Bearer token
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout")
                        .permitAll()
                // Open the sign-up: a new account always gets the CLIENT role, only an admin can change it later
                .requestMatchers(HttpMethod.POST, "/api/users").permitAll()
                // Let any signed-in user manage their own data: the user comes from the token, not the URL
                .requestMatchers("/api/me/**").authenticated()

                // Reserve the stock to admins, even for reading (before the catalog GET rule)
                .requestMatchers("/api/editions/*/stock").hasRole(ADMIN)
                // Let any signed-in user review a game (before the catalog admin rule)
                .requestMatchers(HttpMethod.POST, "/api/games/*/notes").authenticated()

                // Open the reading of the catalog and of everyone's notes
                .requestMatchers(HttpMethod.GET, CATALOG_PATHS).permitAll()
                .requestMatchers(HttpMethod.GET, "/api/notes/*", "/api/users/*/notes").permitAll()

                // Reserve any other catalog change (POST, PUT, DELETE) to admins
                .requestMatchers(CATALOG_PATHS).hasRole(ADMIN)
                // Reserve the routes by id to admins: users, all purchases, note moderation
                .requestMatchers("/api/users/**", "/api/purchases/**", "/api/notes/**").hasRole(ADMIN)

                // Deny by default: everything else needs a valid token
                .anyRequest().authenticated();
    }

    /** Hashes the passwords */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Checks the email and password at login */
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(passwordEncoder);
        provider.setUserDetailsService(userDetailsService);
        return new ProviderManager(provider);
    }
}
