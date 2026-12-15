package com.wildliferescue.filehandling;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

// Records system events in logs/system.log
public final class ActivityLogger {

    private static final String LOG_FILE = "logs/system.log";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Logger LOGGER = createLogger();

    private ActivityLogger() {
    }

    private static Logger createLogger() {
        Logger logger = Logger.getLogger("wildliferescue");
        logger.setUseParentHandlers(false);
        try {
            Files.createDirectories(Path.of(LOG_FILE).getParent());
            FileHandler handler = new FileHandler(LOG_FILE, true);
            handler.setFormatter(new LineFormatter());
            logger.addHandler(handler);
        } catch (IOException e) {
            System.out.println("Logging is turned off: " + e.getMessage());
        }
        return logger;
    }

    public static void info(String message) {
        LOGGER.info(message);
    }

    public static void warning(String message) {
        LOGGER.warning(message);
    }

    // One line per event: time, level, thread and message
    private static class LineFormatter extends Formatter {
        @Override
        public String format(LogRecord record) {
            return String.format("%s [%s] [%s] %s%n", LocalDateTime.now().format(TIME), record.getLevel(),
                    Thread.currentThread().getName(), record.getMessage());
        }
    }
}
