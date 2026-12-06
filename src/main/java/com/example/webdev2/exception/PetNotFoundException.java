package com.example.webdev2.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Custom runtime exception thrown when a requested clinic pet cannot be located.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class PetNotFoundException extends ResourceNotFoundException {

    public PetNotFoundException(Long id) {
        super("Pet", id);
    }
}
