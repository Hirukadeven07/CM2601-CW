package com.wildliferescue.filehandling;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Records system events in logs/system.log
public class ActivityLogger {

    private static final String LOG_FOLDER = "logs";
    private static final String LOG_FILE = LOG_FOLDER + "/system.log";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ActivityLogger() {
    }

    public static void info(String message) {
        write("INFO", message);
    }

    public static void warning(String message) {
        write("WARNING", message);
    }

    // synchronized so lines from different threads never mix
    private static synchronized void write(String level, String message) {
        new File(LOG_FOLDER).mkdirs();
        String line = LocalDateTime.now().format(TIME) + " [" + level + "] ["
                + Thread.currentThread().getName() + "] " + message;
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(LOG_FILE, true))) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            System.out.println("Could not write to the log file: " + e.getMessage());
        }
    }
}
