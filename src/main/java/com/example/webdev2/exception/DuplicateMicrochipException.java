package com.example.webdev2.exception;

/**
 * Thrown when attempting to create or update a pet with a microchip number
 * that already belongs to another registered pet (HTTP 409 Conflict).
 */
public class DuplicateMicrochipException extends RuntimeException {

    public DuplicateMicrochipException(String microchipNumber) {
        super("A pet with microchipNumber '" + microchipNumber + "' already exists.");
    }
}
