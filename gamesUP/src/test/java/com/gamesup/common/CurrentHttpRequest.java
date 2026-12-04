package com.gamesup.common;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Sets the current HTTP request for controller unit tests: ServletUriComponentsBuilder
 * reads it to build the Location header, and no Spring context sets it there.
 */
public final class CurrentHttpRequest {

    private CurrentHttpRequest() {
    }

    /** Makes the given request the current one, e.g. set("POST", "/api/authors"). */
    public static void set(String method, String requestUri) {
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest(method, requestUri)));
    }

    /** Removes the current request, so that no test depends on another one. */
    public static void clear() {
        RequestContextHolder.resetRequestAttributes();
    }
}
