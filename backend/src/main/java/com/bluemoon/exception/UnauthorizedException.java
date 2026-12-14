package com.bluemoon.exception;

/**
 * Exception thrown when authentication fails due to invalid credentials,
 * inactive user accounts, or expired/invalid access tokens.
 * Maps to HTTP 401 Unauthorized.
 */
public class UnauthorizedException extends RuntimeException {

    /**
     * Constructs a new {@code UnauthorizedException} with the specified detail message.
     *
     * @param message the detail message describing the authentication failure
     */
    public UnauthorizedException(String message) {
        super(message);
    }
}