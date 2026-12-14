package com.wildliferescue.exception;

// Wraps file read/write failures
public class DataFileException extends RescueException {

    public DataFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
