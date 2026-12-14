package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Staff member who manages the rescue teams
public class RescueCoordinator {

    private final String staffId;
    private final String name;
    private final List<RescueTeam> managedTeams = new ArrayList<>();

    public RescueCoordinator(String staffId, String name) throws InvalidInputException {
        if (staffId == null || staffId.isBlank() || name == null || name.isBlank()) {
            throw new InvalidInputException("Coordinator staff ID and name are required.");
        }
        this.staffId = staffId.trim();
        this.name = name.trim();
    }

    public void registerTeam(RescueTeam team) {
        if (!managedTeams.contains(team)) {
            managedTeams.add(team);
        }
    }

    public List<RescueTeam> getManagedTeams() {
        return Collections.unmodifiableList(managedTeams);
    }

    public String getStaffId() {
        return staffId;
    }

    public String getName() {
        return name;
    }
}
