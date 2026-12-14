package com.wildliferescue.exception;

// No incident matches the given ID
public class IncidentNotFoundException extends RescueException {

    public IncidentNotFoundException(String message) {
        super(message);
    }
}
