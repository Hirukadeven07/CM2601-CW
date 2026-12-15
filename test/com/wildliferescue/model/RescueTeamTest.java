package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidTeamException;
import com.wildliferescue.exception.MissingEquipmentException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.exception.TeamUnavailableException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RescueTeamTest {

    private RescueTeam birdTeam(int maxIncidents) throws InvalidTeamException {
        RescueTeam team = new RescueTeam("T001", Zone.CENTRAL, List.of(AnimalCategory.BIRD),
                List.of("Bird Handling"), maxIncidents);
        team.addEquipment(new Equipment("EQ-1", "Animal Carrier"));
        return team;
    }

    private RescueIncident incident(String id, AnimalCategory type, String equipment) throws RescueException {
        Reporter reporter = new Reporter("Kamal Perera", "0771234567", "");
        return new RescueIncident(id, type, "", false, AnimalCondition.INJURED, "Galle Face Green", Zone.CENTRAL,
                3, 1, false, equipment, reporter);
    }

    @Test
    void newTeamIsAvailable() throws InvalidTeamException {
        RescueTeam team = birdTeam(2);
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        assertTrue(team.isAvailable());
    }

    @Test
    void capacityAboveFiveIsRejected() {
        assertThrows(InvalidTeamException.class, () -> birdTeam(6));
    }

    @Test
    void assignmentUpdatesTeamAndIncident() throws RescueException {
        RescueTeam team = birdTeam(2);
        RescueIncident incident = incident("INC-0001", AnimalCategory.BIRD, "Animal Carrier");
        team.assignIncident(incident);
        assertEquals(TeamStatus.ASSIGNED, team.getStatus());
        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
        assertSame(team, incident.getAssignedTeam());
    }

    @Test
    void unavailableTeamIsRefused() throws RescueException {
        RescueTeam team = birdTeam(2);
        team.setAvailability(false);
        RescueIncident incident = incident("INC-0001", AnimalCategory.BIRD, "");
        assertThrows(TeamUnavailableException.class, () -> team.assignIncident(incident));
    }

    @Test
    void fullTeamIsRefused() throws RescueException {
        RescueTeam team = birdTeam(1);
        team.assignIncident(incident("INC-0001", AnimalCategory.BIRD, ""));
        assertFalse(team.isAvailable());
        RescueIncident second = incident("INC-0002", AnimalCategory.BIRD, "");
        assertThrows(TeamUnavailableException.class, () -> team.assignIncident(second));
    }

    @Test
    void wrongAnimalTypeIsRefused() throws RescueException {
        RescueTeam team = birdTeam(2);
        RescueIncident incident = incident("INC-0001", AnimalCategory.REPTILE, "");
        assertThrows(InvalidTeamException.class, () -> team.assignIncident(incident));
    }

    @Test
    void missingEquipmentIsRefused() throws RescueException {
        RescueTeam team = birdTeam(2);
        RescueIncident incident = incident("INC-0001", AnimalCategory.BIRD, "Rescue Boat");
        assertThrows(MissingEquipmentException.class, () -> team.assignIncident(incident));
    }

    @Test
    void completingIncidentFreesTeam() throws RescueException {
        RescueTeam team = birdTeam(1);
        RescueIncident incident = incident("INC-0001", AnimalCategory.BIRD, "");
        team.assignIncident(incident);
        team.completeIncident(incident);
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        assertEquals(0, team.getCurrentWorkload());
    }
}
