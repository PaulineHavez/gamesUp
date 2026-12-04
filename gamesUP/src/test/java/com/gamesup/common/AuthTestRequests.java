package com.gamesup.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import jakarta.servlet.http.Cookie;

/** Sends the auth requests that several integration tests need: login and refresh. */
public final class AuthTestRequests {

    /** Name of the cookie that carries the refresh token, as set by AuthController. */
    public static final String REFRESH_TOKEN_COOKIE = "refresh_token";

    private AuthTestRequests() {
    }

    /** Sends a login request with the given credentials and returns its response. */
    public static ResultActions performLogin(MockMvc mockMvc, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    /** Logs in with the given credentials and returns the refresh token cookie set by the server. */
    public static Cookie loginAndGetRefreshCookie(MockMvc mockMvc, String email, String password) throws Exception {
        return performLogin(mockMvc, email, password).andReturn().getResponse().getCookie(REFRESH_TOKEN_COOKIE);
    }

    /** Sends a refresh request with the given cookie and returns its response. */
    public static ResultActions performRefresh(MockMvc mockMvc, Cookie refreshCookie) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie));
    }
}
