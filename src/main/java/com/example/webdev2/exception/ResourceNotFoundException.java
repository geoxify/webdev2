package com.example.webdev2.exception;

/**
 * Custom runtime exception thrown when a requested domain resource cannot be found (HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String resourceName, Long id) {
        super(resourceName + " with ID " + id + " was not found.");
    }
}
