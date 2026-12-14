package com.bluemoon.exception;

/**
 * Exception thrown when client input violates business logic rules
 * (e.g., invalid date ranges, negative payment amounts, or duplicate fee payments).
 * Maps to HTTP 400 Bad Request.
 */
public class BadRequestException extends RuntimeException {

    /**
     * Constructs a new {@code BadRequestException} with the specified detail message.
     *
     * @param message the detail message explaining the business rule violation
     */
    public BadRequestException(String message) {
        super(message);
    }
}