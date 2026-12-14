package com.bluemoon.dto.common;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Standardized error response payload returned by the REST API whenever an exception occurs.
 * Provides consistent error metadata and optional field-level validation details for client applications.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

    /**
     * Timestamp indicating when the error occurred.
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime timestamp;

    /**
     * HTTP status code (e.g., 400, 401, 404, 409, 500).
     */
    private int status;

    /**
     * Short summary or category of the error.
     */
    private String error;

    /**
     * Detailed, human-readable error message describing the failure cause.
     */
    private String message;

    /**
     * Request URI path where the exception was triggered.
     */
    private String path;

    /**
     * Map of invalid request fields to their respective validation error messages.
     */
    private Map<String, String> fieldErrors;
}