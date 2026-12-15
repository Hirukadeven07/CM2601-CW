package com.wildliferescue.service;

import com.wildliferescue.exception.RescueException;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.Reporter;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;
import com.wildliferescue.model.Zone;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamMatcherTest {

    private final TeamMatcher matcher = new TeamMatcher();

    private RescueTeam team(String id, Zone zone, AnimalCategory category, String skill) throws RescueException {
        return new RescueTeam(id, zone, List.of(category), List.of(skill), 3);
    }

    private RescueIncident birdIncident(String id) throws RescueException {
        Reporter reporter = new Reporter("Kamal Perera", "0771234567", "");
        return new RescueIncident(id, AnimalCategory.BIRD, "Pigeon", false, AnimalCondition.INJURED,
                "Galle Face Green", Zone.CENTRAL, 3, 1, false, "", reporter);
    }

    @Test
    void sameZoneTeamComesFirst() throws RescueException {
        RescueTeam north = team("T001", Zone.NORTH, AnimalCategory.BIRD, "Bird Handling");
        RescueTeam central = team("T002", Zone.CENTRAL, AnimalCategory.BIRD, "Bird Handling");
        List<RescueTeam> result = matcher.findSuitableTeams(birdIncident("INC-0001"), List.of(north, central));
        assertEquals(2, result.size());
        assertEquals("T002", result.get(0).getTeamId());
    }

    @Test
    void unsuitableTeamsAreLeftOut() throws RescueException {
        RescueTeam mammals = team("T001", Zone.CENTRAL, AnimalCategory.MAMMAL, "Mammal Handling");
        RescueTeam offDuty = team("T002", Zone.CENTRAL, AnimalCategory.BIRD, "Bird Handling");
        offDuty.setAvailability(false);
        List<RescueTeam> result = matcher.findSuitableTeams(birdIncident("INC-0001"), List.of(mammals, offDuty));
        assertTrue(result.isEmpty());
    }

    @Test
    void lessBusyTeamComesFirst() throws RescueException {
        RescueTeam busy = team("T001", Zone.CENTRAL, AnimalCategory.BIRD, "Bird Handling");
        RescueTeam free = team("T002", Zone.CENTRAL, AnimalCategory.BIRD, "Bird Handling");
        busy.assignIncident(birdIncident("INC-0009"));
        List<RescueTeam> result = matcher.findSuitableTeams(birdIncident("INC-0001"), List.of(busy, free));
        assertEquals("T002", result.get(0).getTeamId());
    }

    @Test
    void concurrentSearchGivesOneResultPerIncident() throws Exception {
        RescueTeam team = team("T001", Zone.CENTRAL, AnimalCategory.BIRD, "Bird Handling");
        List<RescueIncident> pending = List.of(birdIncident("INC-0001"), birdIncident("INC-0002"),
                birdIncident("INC-0003"));
        List<List<RescueTeam>> results = matcher.searchConcurrently(pending, List.of(team));
        assertEquals(3, results.size());
        for (List<RescueTeam> result : results) {
            assertEquals("T001", result.get(0).getTeamId());
        }
    }
}
