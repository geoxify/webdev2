package com.example.catalog.exception;

/**
 * Exception thrown when an operation conflicts with existing domain state or constraints.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
