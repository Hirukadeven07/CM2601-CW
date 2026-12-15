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
import com.wildliferescue.model.Zone;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.function.Supplier;

public class IncidentFileManager extends FileManager<RescueIncident> {

    private static final String HEADER = "incidentId,animalType,species,animalTrait,condition,location,zone,"
            + "environmentalRisk,numberOfAnimals,immediateDanger,specialRequirements,reporterName,"
            + "reporterPhone,reporterEmail,priorityScore,priorityLevel,status,assignedTeamId,reportedAt";

    public IncidentFileManager(String filePath) {
        super(filePath, HEADER);
    }

    @Override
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

    // Incoming reports have no ID, priority or status yet
    public RescueIncident parseIncomingReport(String line, Supplier<String> idSupplier) throws RescueException {
        String[] p = splitRow(line, 13);
        AnimalCategory type = AnimalCategory.fromString(p[0]);
        AnimalCondition condition = AnimalCondition.fromString(p[3]);
        boolean trait = parseYesNo(p[2], "animalTrait");
        int risk = parseInt(p[6], "environmentalRisk");
        int count = parseInt(p[7], "numberOfAnimals");
        boolean danger = parseYesNo(p[8], "immediateDanger");
        Reporter reporter = new Reporter(p[10], p[11], p[12]);
        // Checked here so an ID is only used for a valid report
        if (p[4].isEmpty()) {
            throw new MissingLocationException("Location is missing.");
        }
        Zone zone = Zone.fromString(p[5]);
        if (risk < 1 || risk > 5 || count < 1) {
            throw new InvalidCsvDataException("Risk must be 1-5 and number of animals at least 1.");
        }
        return new RescueIncident(idSupplier.get(), type, p[1], trait, condition, p[4], zone, risk, count, danger,
                p[9], reporter);
    }
}
