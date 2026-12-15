package com.wildliferescue.model;

import com.wildliferescue.exception.MissingLocationException;

// City area of an incident or a team's base
public enum Zone {
    NORTH, SOUTH, EAST, WEST, CENTRAL;

    public static Zone fromString(String value) throws MissingLocationException {
        if (value != null) {
            for (Zone zone : values()) {
                if (zone.name().equalsIgnoreCase(value.trim())) {
                    return zone;
                }
            }
        }
        throw new MissingLocationException("Invalid or missing zone '" + value + "'.");
    }

    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
