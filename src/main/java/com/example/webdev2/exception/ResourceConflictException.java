package com.example.webdev2.exception;

/**
 * Thrown when a state transition, duplicate business slot, or referential integrity rule
 * prevents completing an operation (HTTP 409 Conflict).
 */
public class ResourceConflictException extends RuntimeException {

    public ResourceConflictException(String message) {
        super(message);
    }
}
