package com.wildliferescue.exception;

// Incident was reported without a location
public class MissingLocationException extends RescueException {

    public MissingLocationException(String message) {
        super(message);
    }
}
