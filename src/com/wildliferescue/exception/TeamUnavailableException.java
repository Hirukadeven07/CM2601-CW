package com.wildliferescue.exception;

// Team is unavailable or already at full capacity
public class TeamUnavailableException extends RescueException {

    public TeamUnavailableException(String message) {
        super(message);
    }
}
