package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReporterTest {

    @Test
    void validDetailsAreAccepted() throws InvalidInputException {
        Reporter reporter = new Reporter(" Nimali Silva ", "+94771234567", "nimali@mail.com");
        assertEquals("Nimali Silva", reporter.getName());
        assertEquals("+94771234567", reporter.getPhone());
    }

    @Test
    void emailIsOptional() throws InvalidInputException {
        Reporter reporter = new Reporter("Nimali Silva", "0771234567", "");
        assertEquals("", reporter.getEmail());
    }

    @Test
    void invalidPhoneIsRejected() {
        assertThrows(InvalidInputException.class, () -> new Reporter("Nimali Silva", "12ab", ""));
    }

    @Test
    void invalidEmailIsRejected() {
        assertThrows(InvalidInputException.class, () -> new Reporter("Nimali Silva", "0771234567", "kamal@"));
    }

    @Test
    void missingNameIsRejected() {
        assertThrows(InvalidInputException.class, () -> new Reporter("", "0771234567", ""));
    }
}
