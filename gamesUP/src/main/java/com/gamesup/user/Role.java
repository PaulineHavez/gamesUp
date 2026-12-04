package com.gamesup.user;

public enum Role {
    CLIENT, ADMIN;

    private static final String AUTHORITY_PREFIX = "ROLE_";

    /** Returns the authority checked by hasRole(), e.g. "ROLE_CLIENT". */
    public String toAuthority() {
        return AUTHORITY_PREFIX + name();
    }
}
