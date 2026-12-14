package com.wildliferescue.exception;

// A CSV row has missing or badly formatted values
public class InvalidCsvDataException extends RescueException {

    public InvalidCsvDataException(String message) {
        super(message);
    }
}
