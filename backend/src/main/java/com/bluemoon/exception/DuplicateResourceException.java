package com.bluemoon.exception;

/**
 * Exception thrown when an operation attempts to create or update a resource with a value
 * that violates a uniqueness constraint (e.g., duplicate username, apartment code, CCCD, or license plate).
 * Maps to HTTP 409 Conflict.
 */
public class DuplicateResourceException extends RuntimeException {

    /**
     * Constructs a new {@code DuplicateResourceException} with the specified detail message.
     *
     * @param message the detail message describing the duplicate conflict
     */
    public DuplicateResourceException(String message) {
        super(message);
    }
}