package com.wildliferescue.model;

// Anything that can be written as one CSV row
public interface CsvSerializable {

    String DELIMITER = ",";

    String toCsv();
}
