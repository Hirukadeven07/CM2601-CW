package com.wildliferescue.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

// Reads console input and keeps asking until the value is valid
public class InputHelper {

    private static final String PHONE_PATTERN = "\\+?\\d{9,15}";
    private static final String EMAIL_PATTERN = "[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+";

    private final Scanner scanner;

    public InputHelper(Scanner scanner) {
        this.scanner = scanner;
    }

    public String readLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    // Commas, semicolons and colons would break the CSV files
    public String readText(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (value.isEmpty()) {
                System.out.println("  This field is required.");
            } else if (value.matches(".*[,;:].*")) {
                System.out.println("  Please do not use , ; or : in this field.");
            } else {
                return value;
            }
        }
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String value = readLine(prompt);
            try {
                int number = Integer.parseInt(value);
                if (number >= min && number <= max) {
                    return number;
                }
                System.out.println("  Enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  '" + value + "' is not a whole number.");
            }
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String value = readLine(prompt + " (y/n): ").toLowerCase();
            if (value.equals("y") || value.equals("yes")) {
                return true;
            }
            if (value.equals("n") || value.equals("no")) {
                return false;
            }
            System.out.println("  Please answer y or n.");
        }
    }

    public String readPhone(String prompt) {
        while (true) {
            String value = readLine(prompt).replace(" ", "");
            if (value.matches(PHONE_PATTERN)) {
                return value;
            }
            System.out.println("  Phone number must have 9-15 digits, e.g. 0771234567.");
        }
    }

    public String readOptionalEmail(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (value.isEmpty() || value.matches(EMAIL_PATTERN)) {
                return value;
            }
            System.out.println("  Invalid email address. Leave blank to skip.");
        }
    }

    // Prints numbered options and returns the index of the one chosen
    public int readChoice(String title, Object[] options) {
        printOptions(title, options);
        return readInt("Choose 1-" + options.length + ": ", 1, options.length) - 1;
    }

    // Accepts a list such as 1,3,4 and returns the chosen indexes
    public List<Integer> readMultipleChoice(String title, Object[] options, boolean allowNone) {
        printOptions(title, options);
        String hint = allowNone ? " (e.g. 1,3 or 0 for none): " : " (e.g. 1,3): ";
        while (true) {
            String value = readLine("Choose" + hint);
            if (allowNone && value.equals("0")) {
                return new ArrayList<>();
            }
            List<Integer> chosen = parseSelection(value, options.length);
            if (chosen != null && !chosen.isEmpty()) {
                return chosen;
            }
            System.out.println("  Invalid selection.");
        }
    }

    private void printOptions(String title, Object[] options) {
        System.out.println(title);
        for (int i = 0; i < options.length; i++) {
            System.out.printf("  %d. %s%n", i + 1, options[i]);
        }
    }

    private List<Integer> parseSelection(String value, int optionCount) {
        List<Integer> chosen = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                int index = Integer.parseInt(part.trim()) - 1;
                if (index < 0 || index >= optionCount) {
                    return null;
                }
                if (!chosen.contains(index)) {
                    chosen.add(index);
                }
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return chosen;
    }
}
