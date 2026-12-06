package com.example.webdev2.dto;

import java.time.Instant;
import java.util.List;

/**
 * Consistent JSON error payload returned by {@link com.example.webdev2.exception.GlobalExceptionHandler}
 * for all REST API error responses.
 */
public class ErrorResponse {

    private int status;
    private String message;
    private Instant timestamp;
    private List<FieldError> errors;

    public ErrorResponse() {
    }

    public ErrorResponse(int status, String message, Instant timestamp, List<FieldError> errors) {
        this.status = status;
        this.message = message;
        this.timestamp = timestamp;
        this.errors = errors;
    }

    public static ErrorResponse of(int status, String message) {
        return new ErrorResponse(status, message, Instant.now(), null);
    }

    public static ErrorResponse withErrors(int status, String message, List<FieldError> errors) {
        return new ErrorResponse(status, message, Instant.now(), errors);
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public List<FieldError> getErrors() {
        return errors;
    }

    public void setErrors(List<FieldError> errors) {
        this.errors = errors;
    }

    /**
     * Field-level validation failure entry.
     */
    public record FieldError(String field, String message) {
    }
}
