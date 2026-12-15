package com.wildliferescue.service;

import com.wildliferescue.exception.IncidentNotFoundException;
import com.wildliferescue.exception.InvalidStatusException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.filehandling.IncidentFileManager;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.IncidentStatus;
import com.wildliferescue.model.Reporter;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;
import com.wildliferescue.model.TeamStatus;
import com.wildliferescue.model.Zone;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IncidentManagerTest {

    // Saves to a temporary folder, not the real data files
    @TempDir
    Path folder;

    private IncidentManager manager;
    private Path csvFile;

    @BeforeEach
    void setUp() {
        csvFile = folder.resolve("incidents.csv");
        manager = new IncidentManager(new PriorityCalculator(), new IncidentFileManager(csvFile.toString()));
    }

    private RescueIncident incident(AnimalCondition condition, int risk) throws RescueException {
        Reporter reporter = new Reporter("Kamal Perera", "0771234567", "");
        return new RescueIncident(manager.generateIncidentId(), AnimalCategory.BIRD, "Pigeon", false, condition,
                "Galle Face Green", Zone.CENTRAL, risk, 1, false, "", reporter);
    }

    @Test
    void idsAreUniqueAndFormatted() {
        assertEquals("INC-0001", manager.generateIncidentId());
        assertEquals("INC-0002", manager.generateIncidentId());
    }

    @Test
    void reportedIncidentIsSavedToFile() throws Exception {
        String id = manager.reportIncident(incident(AnimalCondition.INJURED, 5));
        assertTrue(Files.readString(csvFile).contains(id));
    }

    @Test
    void pendingListStartsWithHighestPriority() throws RescueException {
        manager.reportIncident(incident(AnimalCondition.DISPLACED, 1));
        String urgent = manager.reportIncident(incident(AnimalCondition.INJURED, 5));
        List<RescueIncident> pending = manager.getPendingIncidents();
        assertEquals(2, pending.size());
        assertEquals(urgent, pending.get(0).getIncidentId());
    }

    @Test
    void unknownIdIsReported() {
        assertThrows(IncidentNotFoundException.class, () -> manager.findById("INC-9999"));
    }

    @Test
    void incidentCannotBeAssignedTwice() throws RescueException {
        String id = manager.reportIncident(incident(AnimalCondition.INJURED, 3));
        RescueTeam team = new RescueTeam("T001", Zone.CENTRAL, List.of(AnimalCategory.BIRD),
                List.of("Bird Handling"), 2);
        manager.assignTeam(id, team);
        assertThrows(InvalidStatusException.class, () -> manager.assignTeam(id, team));
    }

    @Test
    void rescuedIncidentReleasesTeam() throws RescueException {
        String id = manager.reportIncident(incident(AnimalCondition.INJURED, 3));
        RescueTeam team = new RescueTeam("T001", Zone.CENTRAL, List.of(AnimalCategory.BIRD),
                List.of("Bird Handling"), 1);
        manager.assignTeam(id, team);
        manager.updateStatus(id, IncidentStatus.RESCUED);
        assertEquals(IncidentStatus.RESCUED, manager.findById(id).getStatus());
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        assertTrue(manager.getPendingIncidents().isEmpty());
    }
}
