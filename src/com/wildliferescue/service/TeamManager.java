package com.wildliferescue.service;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.InvalidTeamException;
import com.wildliferescue.filehandling.ActivityLogger;
import com.wildliferescue.filehandling.TeamFileManager;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class TeamManager {

    // TreeMap keeps the teams sorted by ID
    private final Map<String, RescueTeam> teams = new TreeMap<>();
    private final TeamMatcher teamMatcher;
    private final TeamFileManager fileManager;

    public TeamManager(TeamMatcher teamMatcher, TeamFileManager fileManager) {
        this.teamMatcher = teamMatcher;
        this.fileManager = fileManager;
    }

    // Returns the rows that could not be loaded
    public List<String> loadTeams() throws DataFileException {
        List<RescueTeam> loaded = fileManager.loadAll();
        List<String> problems = fileManager.getLoadErrors();
        for (RescueTeam team : loaded) {
            try {
                registerTeam(team);
            } catch (InvalidTeamException e) {
                problems.add(e.getMessage());
            }
        }
        ActivityLogger.info("Loaded " + teams.size() + " team(s)");
        for (String problem : problems) {
            ActivityLogger.warning("Skipped team row: " + problem);
        }
        return problems;
    }

    public synchronized void saveTeams() throws DataFileException {
        fileManager.saveAll(new ArrayList<>(teams.values()));
    }

    public synchronized void registerTeam(RescueTeam team) throws InvalidTeamException {
        String key = team.getTeamId().toUpperCase();
        if (teams.containsKey(key)) {
            throw new InvalidTeamException("Team ID " + team.getTeamId() + " already exists.");
        }
        if (team.getMembers().isEmpty()) {
            throw new InvalidTeamException("Team " + team.getTeamId() + " needs at least one member.");
        }
        teams.put(key, team);
    }

    public synchronized RescueTeam findById(String teamId) throws InvalidTeamException {
        RescueTeam team = null;
        if (teamId != null) {
            team = teams.get(teamId.trim().toUpperCase());
        }
        if (team == null) {
            throw new InvalidTeamException("No team found with ID '" + teamId + "'.");
        }
        return team;
    }

    public synchronized List<RescueTeam> getAllTeams() {
        return new ArrayList<>(teams.values());
    }

    public synchronized List<RescueTeam> getAvailableTeams() {
        List<RescueTeam> available = new ArrayList<>();
        for (RescueTeam team : teams.values()) {
            if (team.isAvailable()) {
                available.add(team);
            }
        }
        return available;
    }

    public List<RescueTeam> findSuitableTeams(RescueIncident incident) {
        return teamMatcher.findSuitableTeams(incident, getAllTeams());
    }

    public List<List<RescueTeam>> searchConcurrently(List<RescueIncident> pending) throws InterruptedException {
        return teamMatcher.searchConcurrently(pending, getAllTeams());
    }

    public void setTeamAvailability(String teamId, boolean available)
            throws InvalidTeamException, DataFileException {
        RescueTeam team = findById(teamId);
        team.setAvailability(available);
        saveTeams();
        ActivityLogger.info("Team " + team.getTeamId() + " is now " + team.getStatus());
    }

    public synchronized String generateTeamId() {
        int next = teams.size() + 1;
        while (teams.containsKey(String.format("T%03d", next))) {
            next++;
        }
        return String.format("T%03d", next);
    }
}
