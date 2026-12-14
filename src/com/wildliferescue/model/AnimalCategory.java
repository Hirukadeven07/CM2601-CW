package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidAnimalTypeException;

public enum AnimalCategory {
    BIRD, REPTILE, MAMMAL;

    public static AnimalCategory fromString(String value) throws InvalidAnimalTypeException {
        if (value != null) {
            for (AnimalCategory category : values()) {
                if (category.name().equalsIgnoreCase(value.trim())) {
                    return category;
                }
            }
        }
        throw new InvalidAnimalTypeException("Invalid animal type '" + value + "'. Use bird, reptile or mammal.");
    }

    public String getLabel() {
        return name().charAt(0) + name().substring(1).toLowerCase();
    }

    @Override
    public String toString() {
        return getLabel();
    }
}
