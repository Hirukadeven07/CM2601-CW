package com.wildliferescue.filehandling;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.InvalidTeamException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.Equipment;
import com.wildliferescue.model.RescueTeam;
import com.wildliferescue.model.TeamMember;
import com.wildliferescue.model.TeamStatus;
import com.wildliferescue.model.Zone;

import java.util.ArrayList;
import java.util.List;

public class TeamFileManager extends FileManager {

    private static final String HEADER =
            "teamId,baseZone,animalCategories,skills,equipment,members,status,maxSimultaneousIncidents";

    public TeamFileManager(String filePath) {
        super(filePath, HEADER);
    }

    public List<RescueTeam> loadAll() throws DataFileException {
        clearLoadErrors();
        List<RescueTeam> teams = new ArrayList<>();
        int rowNumber = 0;
        for (String line : readDataLines(filePath)) {
            rowNumber++;
            try {
                teams.add(parseLine(line));
            } catch (RescueException e) {
                addLoadError(rowNumber, e.getMessage());
            }
        }
        return teams;
    }

    public void saveAll(List<RescueTeam> teams) throws DataFileException {
        List<String> rows = new ArrayList<>();
        for (RescueTeam team : teams) {
            rows.add(team.toCsv());
        }
        writeRows(rows);
    }

    // Lists inside a column are separated by ';' and parts of an item by ':'
    protected RescueTeam parseLine(String line) throws RescueException {
        String[] p = splitRow(line, 8);

        List<AnimalCategory> categories = new ArrayList<>();
        for (String category : splitList(p[2])) {
            categories.add(AnimalCategory.fromString(category));
        }
        List<String> skills = new ArrayList<>();
        for (String skill : splitList(p[3])) {
            if (!RescueTeam.isKnownSkill(skill)) {
                throw new InvalidTeamException("Unknown skill '" + skill + "' for team " + p[0] + ".");
            }
            skills.add(skill);
        }

        RescueTeam team = new RescueTeam(p[0], Zone.fromString(p[1]), categories, skills,
                parseInt(p[7], "maxSimultaneousIncidents"));

        for (String item : splitList(p[4])) {
            String[] parts = item.split(":");
            if (parts.length != 2) {
                throw new InvalidTeamException("Bad equipment entry '" + item + "' for team " + p[0] + ".");
            }
            team.addEquipment(new Equipment(parts[0].trim(), parts[1].trim()));
        }
        for (String entry : splitList(p[5])) {
            String[] parts = entry.split(":");
            if (parts.length != 3) {
                throw new InvalidTeamException("Bad member entry '" + entry + "' for team " + p[0] + ".");
            }
            team.addMember(new TeamMember(parts[0], parts[1], parts[2]));
        }
        if (team.getMembers().isEmpty()) {
            throw new InvalidTeamException("Team " + p[0] + " has no members.");
        }
        team.restoreStatus(TeamStatus.fromString(p[6]));
        return team;
    }

    private List<String> splitList(String value) {
        List<String> items = new ArrayList<>();
        for (String item : value.split(";")) {
            if (!item.isBlank()) {
                items.add(item.trim());
            }
        }
        return items;
    }
}
