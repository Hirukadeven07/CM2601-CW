package com.wildliferescue.exception;

// Team does not carry the equipment the incident needs
public class MissingEquipmentException extends RescueException {

    public MissingEquipmentException(String message) {
        super(message);
    }
}
