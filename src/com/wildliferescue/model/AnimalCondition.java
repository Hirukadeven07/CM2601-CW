package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;

public enum AnimalCondition {
    INJURED, TRAPPED, DISPLACED, ABANDONED;

    public static AnimalCondition fromString(String value) throws InvalidInputException {
        if (value != null) {
            for (AnimalCondition condition : values()) {
                if (condition.name().equalsIgnoreCase(value.trim())) {
                    return condition;
                }
            }
        }
        throw new InvalidInputException("Invalid animal condition '" + value + "'.");
    }

    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
