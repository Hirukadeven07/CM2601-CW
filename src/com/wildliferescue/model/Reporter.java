package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;

// Person who reported the incident
public class Reporter {

    private final String name;
    private final String phone;
    private final String email;

    public Reporter(String name, String phone, String email) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Reporter name is required.");
        }
        if (phone == null || !phone.trim().matches("\\+?\\d{9,15}")) {
            throw new InvalidInputException("Invalid reporter phone number '" + phone + "'.");
        }
        if (email != null && !email.isBlank() && !email.trim().matches("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")) {
            throw new InvalidInputException("Invalid reporter email '" + email + "'.");
        }
        this.name = name.trim();
        this.phone = phone.trim();
        this.email = email == null ? "" : email.trim();
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getContactDetails() {
        return name + ", " + phone + (email.isEmpty() ? "" : ", " + email);
    }
}
