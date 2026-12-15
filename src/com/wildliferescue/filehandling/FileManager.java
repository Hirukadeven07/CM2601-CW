package com.wildliferescue.filehandling;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.InvalidCsvDataException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.model.CsvSerializable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

// Template method: shared CSV logic, subclasses only decide how to turn a row into an object
public abstract class FileManager<T extends CsvSerializable> {

    private static final String REPORT_FOLDER = "reports";

    protected final String filePath;
    private final String header;
    private final List<String> loadErrors = new ArrayList<>();

    public FileManager(String filePath, String header) {
        this.filePath = filePath;
        this.header = header;
    }

    // Bad rows are skipped and recorded so one typo does not stop the whole load
    public final List<T> loadAll() throws DataFileException {
        loadErrors.clear();
        List<T> items = new ArrayList<>();
        int lineNumber = 0;
        for (String line : readDataLines(filePath)) {
            lineNumber++;
            try {
                items.add(parseLine(line));
            } catch (RescueException e) {
                loadErrors.add("Row " + lineNumber + ": " + e.getMessage());
            }
        }
        return items;
    }

    // Returns every non-empty line after the header
    public List<String> readDataLines(String path) throws DataFileException {
        List<String> lines = new ArrayList<>();
        if (!new File(path).exists()) {
            return lines;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                if (!line.trim().isEmpty()) {
                    lines.add(line);
                }
            }
        } catch (IOException e) {
            throw new DataFileException("Could not read file " + path + ".", e);
        }
        return lines;
    }

    // Only one thread at a time can rewrite the file
    public synchronized void saveAll(List<T> items) throws DataFileException {
        makeParentFolder(new File(filePath));
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(filePath))) {
            writer.write(header);
            writer.newLine();
            for (T item : items) {
                writer.write(item.toCsv());
                writer.newLine();
            }
        } catch (IOException e) {
            throw new DataFileException("Could not save file " + filePath + ".", e);
        }
    }

    public String saveReport(List<String> lines, String fileName) throws DataFileException {
        File file = new File(REPORT_FOLDER, fileName);
        makeParentFolder(file);
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
        } catch (IOException e) {
            throw new DataFileException("Could not write report " + file + ".", e);
        }
        return file.getAbsolutePath();
    }

    public List<String> getLoadErrors() {
        return new ArrayList<>(loadErrors);
    }

    protected abstract T parseLine(String line) throws RescueException;

    protected String[] splitRow(String line, int expectedColumns) throws InvalidCsvDataException {
        String[] parts = line.split(CsvSerializable.DELIMITER, -1);
        if (parts.length != expectedColumns) {
            throw new InvalidCsvDataException("Expected " + expectedColumns + " columns but found "
                    + parts.length + ".");
        }
        for (int i = 0; i < parts.length; i++) {
            parts[i] = parts[i].trim();
        }
        return parts;
    }

    protected int parseInt(String value, String field) throws InvalidCsvDataException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new InvalidCsvDataException("'" + value + "' is not a valid number for " + field + ".");
        }
    }

    protected boolean parseYesNo(String value, String field) throws InvalidCsvDataException {
        if (value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("no") || value.equalsIgnoreCase("false")) {
            return false;
        }
        throw new InvalidCsvDataException("'" + value + "' is not yes/no for " + field + ".");
    }

    private void makeParentFolder(File file) {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
    }
}
