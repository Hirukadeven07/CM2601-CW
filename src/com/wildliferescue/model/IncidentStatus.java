package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;

public enum IncidentStatus {
    PENDING_ASSIGNMENT, ASSIGNED, IN_PROGRESS, RESCUED, CLOSED;

    public static IncidentStatus fromString(String value) throws InvalidInputException {
        if (value != null) {
            for (IncidentStatus status : values()) {
                if (status.name().equalsIgnoreCase(value.trim())) {
                    return status;
                }
            }
        }
        throw new InvalidInputException("Invalid incident status '" + value + "'.");
    }

    public boolean isActive() {
        return this == ASSIGNED || this == IN_PROGRESS;
    }

    public boolean isCompleted() {
        return this == RESCUED || this == CLOSED;
    }

    public String getLabel() {
        String text = name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
