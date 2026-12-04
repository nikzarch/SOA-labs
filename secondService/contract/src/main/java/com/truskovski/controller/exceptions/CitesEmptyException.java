package com.truskovski.controller.exceptions;

import jakarta.ejb.ApplicationException;

@ApplicationException
public class CitesEmptyException extends RuntimeException {
    public CitesEmptyException(String message) {
        super(message);
    }
}
