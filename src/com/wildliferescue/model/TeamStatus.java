package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidTeamException;

public enum TeamStatus {
    AVAILABLE, ASSIGNED, UNAVAILABLE;

    public static TeamStatus fromString(String value) throws InvalidTeamException {
        if (value != null) {
            for (TeamStatus status : values()) {
                if (status.name().equalsIgnoreCase(value.trim())) {
                    return status;
                }
            }
        }
        throw new InvalidTeamException("Invalid team status '" + value + "'.");
    }

    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
