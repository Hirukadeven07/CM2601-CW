package com.wildliferescue.exception;

// General validation failure for user or file input
public class InvalidInputException extends RescueException {

    public InvalidInputException(String message) {
        super(message);
    }
}
