package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;
import com.wildliferescue.exception.InvalidPriorityException;
import com.wildliferescue.exception.InvalidStatusException;
import com.wildliferescue.exception.MissingLocationException;
import com.wildliferescue.exception.RescueException;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class RescueIncident implements CsvSerializable, Comparable<RescueIncident> {

    private final String incidentId;
    private final Animal animal;
    private final String location;
    private final Zone zone;
    private final int environmentalRisk;
    private final int numberOfAnimals;
    private final boolean immediateDanger;
    private final String specialRequirements;
    private final Reporter reporter;
    private final LocalDateTime reportedAt;
    private int priorityScore;
    private PriorityLevel priorityLevel;
    private IncidentStatus status;
    private RescueTeam assignedTeam;
    private String assignedTeamId;

    // New report
    public RescueIncident(String incidentId, AnimalCategory animalType, String species, boolean animalTrait,
                          AnimalCondition condition, String location, Zone zone, int environmentalRisk,
                          int numberOfAnimals, boolean immediateDanger, String specialRequirements, Reporter reporter)
            throws RescueException {
        this(incidentId, animalType, species, animalTrait, condition, location, zone, environmentalRisk,
                numberOfAnimals, immediateDanger, specialRequirements, reporter,
                LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
    }

    // Saved report loaded from file
    public RescueIncident(String incidentId, AnimalCategory animalType, String species, boolean animalTrait,
                          AnimalCondition condition, String location, Zone zone, int environmentalRisk,
                          int numberOfAnimals, boolean immediateDanger, String specialRequirements, Reporter reporter,
                          LocalDateTime reportedAt) throws RescueException {
        if (incidentId == null || incidentId.isBlank()) {
            throw new InvalidInputException("Incident ID is required.");
        }
        if (location == null || location.isBlank()) {
            throw new MissingLocationException("Location is missing for incident " + incidentId + ".");
        }
        if (zone == null) {
            throw new MissingLocationException("Zone is missing for incident " + incidentId + ".");
        }
        if (animalType == null || condition == null) {
            throw new InvalidInputException("Animal type and condition are required.");
        }
        if (environmentalRisk < 1 || environmentalRisk > 5) {
            throw new InvalidInputException("Environmental risk must be between 1 and 5.");
        }
        if (numberOfAnimals < 1) {
            throw new InvalidInputException("Number of animals must be at least 1.");
        }
        if (reporter == null) {
            throw new InvalidInputException("Reporter contact details are required.");
        }
        this.incidentId = incidentId.trim();
        this.animal = createAnimal(animalType, species, condition, animalTrait);
        this.location = location.trim();
        this.zone = zone;
        this.environmentalRisk = environmentalRisk;
        this.numberOfAnimals = numberOfAnimals;
        this.immediateDanger = immediateDanger;
        this.specialRequirements = specialRequirements == null ? "" : specialRequirements.trim();
        this.reporter = reporter;
        this.reportedAt = reportedAt;
        this.priorityLevel = PriorityLevel.LOW;
        this.status = IncidentStatus.PENDING_ASSIGNMENT;
    }

    // Composition: the incident creates and owns its animal
    private Animal createAnimal(AnimalCategory type, String species, AnimalCondition condition, boolean trait) {
        String name = (species == null || species.isBlank()) ? type.getLabel() : species.trim();
        switch (type) {
            case BIRD:
                return new Bird(name, condition, trait);
            case REPTILE:
                return new Reptile(name, condition, trait);
            default:
                return new Mammal(name, condition, trait);
        }
    }

    public synchronized void setPriority(int score, PriorityLevel level) throws InvalidPriorityException {
        if (score < 0 || level == null) {
            throw new InvalidPriorityException("Invalid priority for incident " + incidentId + ".");
        }
        this.priorityScore = score;
        this.priorityLevel = level;
    }

    // Called by RescueTeam so both sides of the link stay in sync
    synchronized void setAssignedTeam(RescueTeam team) {
        this.assignedTeam = team;
        this.assignedTeamId = team.getTeamId();
        this.status = IncidentStatus.ASSIGNED;
    }

    // Relinks a saved assignment without touching the status
    synchronized void linkTeam(RescueTeam team) {
        this.assignedTeam = team;
        this.assignedTeamId = team.getTeamId();
    }

    public synchronized void updateStatus(IncidentStatus newStatus) throws InvalidStatusException {
        if (!canMoveTo(newStatus)) {
            throw new InvalidStatusException("Cannot change incident " + incidentId + " from "
                    + status.getLabel() + " to " + newStatus.getLabel() + ".");
        }
        this.status = newStatus;
    }

    private boolean canMoveTo(IncidentStatus next) {
        switch (status) {
            case PENDING_ASSIGNMENT:
                return next == IncidentStatus.CLOSED;
            case ASSIGNED:
                return next == IncidentStatus.IN_PROGRESS || next == IncidentStatus.RESCUED;
            case IN_PROGRESS:
                return next == IncidentStatus.RESCUED;
            case RESCUED:
                return next == IncidentStatus.CLOSED;
            default:
                return false;
        }
    }

    // Used only when loading saved records
    public synchronized void restoreState(IncidentStatus savedStatus, String savedTeamId) {
        this.status = savedStatus;
        this.assignedTeamId = (savedTeamId == null || savedTeamId.isBlank()) ? null : savedTeamId.trim();
    }

    public List<Equipment> getRequiredEquipment() {
        List<Equipment> required = new ArrayList<>();
        if (specialRequirements.isEmpty()) {
            return required;
        }
        int count = 1;
        for (String item : specialRequirements.split(";")) {
            if (!item.isBlank()) {
                required.add(new Equipment("REQ-" + count++, item));
            }
        }
        return required;
    }

    @Override
    public String toCsv() {
        return String.join(DELIMITER,
                incidentId,
                animal.getCategory().name(),
                animal.getSpecies(),
                animal.hasSpecialTrait() ? "yes" : "no",
                animal.getCondition().name(),
                location,
                zone.name(),
                String.valueOf(environmentalRisk),
                String.valueOf(numberOfAnimals),
                immediateDanger ? "yes" : "no",
                specialRequirements,
                reporter.getName(),
                reporter.getPhone(),
                reporter.getEmail(),
                String.valueOf(priorityScore),
                priorityLevel.name(),
                status.name(),
                assignedTeamId == null ? "" : assignedTeamId,
                reportedAt.toString());
    }

    // Critical first, then higher score, then the older report
    @Override
    public int compareTo(RescueIncident other) {
        int byLevel = Integer.compare(priorityLevel.ordinal(), other.priorityLevel.ordinal());
        if (byLevel != 0) {
            return byLevel;
        }
        int byScore = Integer.compare(other.priorityScore, priorityScore);
        if (byScore != 0) {
            return byScore;
        }
        return reportedAt.compareTo(other.reportedAt);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RescueIncident)) {
            return false;
        }
        return incidentId.equals(((RescueIncident) other).incidentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(incidentId);
    }

    public String getIncidentId() {
        return incidentId;
    }

    public Animal getAnimal() {
        return animal;
    }

    public String getLocation() {
        return location;
    }

    public Zone getZone() {
        return zone;
    }

    public int getEnvironmentalRisk() {
        return environmentalRisk;
    }

    public int getNumberOfAnimals() {
        return numberOfAnimals;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public String getSpecialRequirements() {
        return specialRequirements;
    }

    public Reporter getReporter() {
        return reporter;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public synchronized int getPriorityScore() {
        return priorityScore;
    }

    public synchronized PriorityLevel getPriorityLevel() {
        return priorityLevel;
    }

    public synchronized IncidentStatus getStatus() {
        return status;
    }

    public RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public String getAssignedTeamId() {
        return assignedTeamId;
    }
}
