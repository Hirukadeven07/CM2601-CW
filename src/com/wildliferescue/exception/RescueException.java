package com.wildliferescue.exception;

// Base type for all checked errors in the rescue system
public class RescueException extends Exception {

    public RescueException(String message) {
        super(message);
    }

    public RescueException(String message, Throwable cause) {
        super(message, cause);
    }
}
