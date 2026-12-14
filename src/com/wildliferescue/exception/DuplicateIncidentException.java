package com.wildliferescue.exception;

// An incident with the same ID already exists
public class DuplicateIncidentException extends RescueException {

    public DuplicateIncidentException(String message) {
        super(message);
    }
}
