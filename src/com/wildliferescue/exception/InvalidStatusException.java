package com.wildliferescue.exception;

// Status change is not allowed from the current status
public class InvalidStatusException extends RescueException {

    public InvalidStatusException(String message) {
        super(message);
    }
}
