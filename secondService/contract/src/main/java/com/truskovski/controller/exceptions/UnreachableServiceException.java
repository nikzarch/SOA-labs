package com.truskovski.controller.exceptions;

import jakarta.ejb.ApplicationException;

@ApplicationException
public class UnreachableServiceException extends RuntimeException {
    public UnreachableServiceException(String message) {
        super(message);
    }

}
