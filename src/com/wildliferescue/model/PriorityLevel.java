package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidPriorityException;

// Declared in order of urgency, CRITICAL first
public enum PriorityLevel {
    CRITICAL, HIGH, MEDIUM, LOW;

    public static PriorityLevel fromString(String value) throws InvalidPriorityException {
        if (value != null) {
            for (PriorityLevel level : values()) {
                if (level.name().equalsIgnoreCase(value.trim())) {
                    return level;
                }
            }
        }
        throw new InvalidPriorityException("Invalid priority level '" + value + "'.");
    }

    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
