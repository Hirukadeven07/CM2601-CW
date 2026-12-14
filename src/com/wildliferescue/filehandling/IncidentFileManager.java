package com.wildliferescue.filehandling;

import com.wildliferescue.exception.InvalidCsvDataException;
import com.wildliferescue.exception.MissingLocationException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.IncidentStatus;
import com.wildliferescue.model.PriorityLevel;
import com.wildliferescue.model.Reporter;
import com.wildliferescue.model.RescueIncident;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.function.Supplier;

public class IncidentFileManager extends FileManager<RescueIncident> {

    private static final String HEADER = "incidentId,animalType,species,animalTrait,condition,location,"
            + "environmentalRisk,numberOfAnimals,immediateDanger,specialRequirements,reporterName,"
            + "reporterPhone,reporterEmail,priorityScore,priorityLevel,status,assignedTeamId,reportedAt";

    public IncidentFileManager(String filePath) {
        super(filePath, HEADER);
    }

    @Override
    protected RescueIncident parseLine(String line) throws RescueException {
        String[] p = splitRow(line, 18);
        LocalDateTime reportedAt;
        try {
            reportedAt = LocalDateTime.parse(p[17]);
        } catch (DateTimeParseException e) {
            throw new InvalidCsvDataException("Invalid report date '" + p[17] + "'.");
        }
        Reporter reporter = new Reporter(p[10], p[11], p[12]);
        RescueIncident incident = new RescueIncident(p[0], AnimalCategory.fromString(p[1]), p[2],
                parseYesNo(p[3], "animalTrait"), AnimalCondition.fromString(p[4]), p[5],
                parseInt(p[6], "environmentalRisk"), parseInt(p[7], "numberOfAnimals"),
                parseYesNo(p[8], "immediateDanger"), p[9], reporter, reportedAt);
        incident.setPriority(parseInt(p[13], "priorityScore"), PriorityLevel.fromString(p[14]));
        incident.restoreState(IncidentStatus.fromString(p[15]), p[16]);
        return incident;
    }

    // Incoming reports have no ID, priority or status yet
    public RescueIncident parseIncomingReport(String line, Supplier<String> idSupplier) throws RescueException {
        String[] p = splitRow(line, 12);
        AnimalCategory type = AnimalCategory.fromString(p[0]);
        AnimalCondition condition = AnimalCondition.fromString(p[3]);
        boolean trait = parseYesNo(p[2], "animalTrait");
        int risk = parseInt(p[5], "environmentalRisk");
        int count = parseInt(p[6], "numberOfAnimals");
        boolean danger = parseYesNo(p[7], "immediateDanger");
        Reporter reporter = new Reporter(p[9], p[10], p[11]);
        // Checked here so an ID is only used for a valid report
        if (p[4].isEmpty()) {
            throw new MissingLocationException("Location is missing.");
        }
        if (risk < 1 || risk > 5 || count < 1) {
            throw new InvalidCsvDataException("Risk must be 1-5 and number of animals at least 1.");
        }
        return new RescueIncident(idSupplier.get(), type, p[1], trait, condition, p[4], risk, count, danger, p[8], reporter);
    }
}
