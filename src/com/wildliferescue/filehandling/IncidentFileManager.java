package com.wildliferescue.filehandling;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.InvalidCsvDataException;
import com.wildliferescue.exception.MissingLocationException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.IncidentStatus;
import com.wildliferescue.model.PriorityLevel;
import com.wildliferescue.model.Reporter;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.Zone;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class IncidentFileManager extends FileManager {

    private static final String HEADER = "incidentId,animalType,species,animalTrait,condition,location,zone,"
            + "environmentalRisk,numberOfAnimals,immediateDanger,specialRequirements,reporterName,"
            + "reporterPhone,reporterEmail,priorityScore,priorityLevel,status,assignedTeamId,reportedAt";

    public IncidentFileManager(String filePath) {
        super(filePath, HEADER);
    }

    public List<RescueIncident> loadAll() throws DataFileException {
        clearLoadErrors();
        List<RescueIncident> incidents = new ArrayList<>();
        int rowNumber = 0;
        for (String line : readDataLines(filePath)) {
            rowNumber++;
            try {
                incidents.add(parseLine(line));
            } catch (RescueException e) {
                addLoadError(rowNumber, e.getMessage());
            }
        }
        return incidents;
    }

    public void saveAll(List<RescueIncident> incidents) throws DataFileException {
        List<String> rows = new ArrayList<>();
        for (RescueIncident incident : incidents) {
            rows.add(incident.toCsv());
        }
        writeRows(rows);
    }

    protected RescueIncident parseLine(String line) throws RescueException {
        String[] p = splitRow(line, 19);
        LocalDateTime reportedAt;
        try {
            reportedAt = LocalDateTime.parse(p[18]);
        } catch (DateTimeParseException e) {
            throw new InvalidCsvDataException("Invalid report date '" + p[18] + "'.");
        }
        Reporter reporter = new Reporter(p[11], p[12], p[13]);
        RescueIncident incident = new RescueIncident(p[0], AnimalCategory.fromString(p[1]), p[2],
                parseYesNo(p[3], "animalTrait"), AnimalCondition.fromString(p[4]), p[5], Zone.fromString(p[6]),
                parseInt(p[7], "environmentalRisk"), parseInt(p[8], "numberOfAnimals"),
                parseYesNo(p[9], "immediateDanger"), p[10], reporter, reportedAt);
        incident.setPriority(parseInt(p[14], "priorityScore"), PriorityLevel.fromString(p[15]));
        incident.restoreState(IncidentStatus.fromString(p[16]), p[17]);
        return incident;
    }

    // Incoming reports have no ID yet, so the row is checked before an ID is given out
    public String[] checkIncomingReport(String line) throws RescueException {
        String[] p = splitRow(line, 13);
        AnimalCategory.fromString(p[0]);
        parseYesNo(p[2], "animalTrait");
        AnimalCondition.fromString(p[3]);
        if (p[4].isEmpty()) {
            throw new MissingLocationException("Location is missing.");
        }
        Zone.fromString(p[5]);
        int risk = parseInt(p[6], "environmentalRisk");
        int count = parseInt(p[7], "numberOfAnimals");
        if (risk < 1 || risk > 5 || count < 1) {
            throw new InvalidCsvDataException("Risk must be 1-5 and number of animals at least 1.");
        }
        parseYesNo(p[8], "immediateDanger");
        new Reporter(p[10], p[11], p[12]);
        return p;
    }

    // Builds the incident from a row that already passed checkIncomingReport
    public RescueIncident createIncomingIncident(String[] p, String incidentId) throws RescueException {
        Reporter reporter = new Reporter(p[10], p[11], p[12]);
        return new RescueIncident(incidentId, AnimalCategory.fromString(p[0]), p[1], parseYesNo(p[2], "animalTrait"),
                AnimalCondition.fromString(p[3]), p[4], Zone.fromString(p[5]), parseInt(p[6], "environmentalRisk"),
                parseInt(p[7], "numberOfAnimals"), parseYesNo(p[8], "immediateDanger"), p[9], reporter);
    }
}
