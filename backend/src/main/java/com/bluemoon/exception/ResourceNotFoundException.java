package com.bluemoon.exception;

/**
 * Exception thrown when a requested domain resource (e.g., apartment, resident, fee campaign)
 * cannot be found in the database. Maps to HTTP 404 Not Found.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Constructs a new {@code ResourceNotFoundException} with the specified detail message.
     *
     * @param message the detail message explaining which resource was not found
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}