package com.wildliferescue.exception;

// Team details are invalid or the team cannot handle the incident
public class InvalidTeamException extends RescueException {

    public InvalidTeamException(String message) {
        super(message);
    }
}
