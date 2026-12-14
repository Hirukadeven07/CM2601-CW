package com.wildliferescue.exception;

// Animal type is not bird, reptile or mammal
public class InvalidAnimalTypeException extends RescueException {

    public InvalidAnimalTypeException(String message) {
        super(message);
    }
}
