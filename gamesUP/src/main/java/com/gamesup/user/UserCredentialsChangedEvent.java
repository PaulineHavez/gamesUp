package com.gamesup.user;

/**
 * Published when a user's password changes or the account is anonymized:
 * their sessions must end, without the user package knowing how.
 *
 * @param userId id of the user whose credentials changed
 */
public record UserCredentialsChangedEvent(String userId) {
}
