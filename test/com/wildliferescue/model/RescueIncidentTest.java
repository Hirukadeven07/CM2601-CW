package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidInputException;
import com.wildliferescue.exception.InvalidStatusException;
import com.wildliferescue.exception.MissingLocationException;
import com.wildliferescue.exception.RescueException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RescueIncidentTest {

    private Reporter reporter() throws InvalidInputException {
        return new Reporter("Kamal Perera", "0771234567", "");
    }

    private RescueIncident incident(AnimalCategory type, String location, int risk, String equipment)
            throws RescueException {
        return new RescueIncident("INC-0001", type, "", false, AnimalCondition.INJURED, location, Zone.NORTH,
                risk, 1, false, equipment, reporter());
    }

    @Test
    void newIncidentIsPending() throws RescueException {
        RescueIncident incident = incident(AnimalCategory.MAMMAL, "Viharamahadevi Park", 3, "");
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
    }

    @Test
    void rightAnimalSubclassIsCreated() throws RescueException {
        assertTrue(incident(AnimalCategory.BIRD, "Park", 3, "").getAnimal() instanceof Bird);
        assertTrue(incident(AnimalCategory.REPTILE, "Park", 3, "").getAnimal() instanceof Reptile);
        assertTrue(incident(AnimalCategory.MAMMAL, "Park", 3, "").getAnimal() instanceof Mammal);
    }

    @Test
    void missingLocationIsRejected() {
        assertThrows(MissingLocationException.class, () -> incident(AnimalCategory.BIRD, " ", 3, ""));
    }

    @Test
    void riskOutsideOneToFiveIsRejected() {
        assertThrows(InvalidInputException.class, () -> incident(AnimalCategory.BIRD, "Park", 6, ""));
        assertThrows(InvalidInputException.class, () -> incident(AnimalCategory.BIRD, "Park", 0, ""));
    }

    @Test
    void requiredEquipmentIsSplitBySemicolon() throws RescueException {
        RescueIncident incident = incident(AnimalCategory.BIRD, "Beira Lake", 3, "Rescue Boat;Catch Net");
        assertEquals(2, incident.getRequiredEquipment().size());
        assertEquals("Rescue Boat", incident.getRequiredEquipment().get(0).getName());
    }

    @Test
    void pendingIncidentCanBeClosed() throws RescueException {
        RescueIncident incident = incident(AnimalCategory.MAMMAL, "Park", 3, "");
        incident.updateStatus(IncidentStatus.CLOSED);
        assertEquals(IncidentStatus.CLOSED, incident.getStatus());
    }

    @Test
    void pendingIncidentCannotBeRescued() throws RescueException {
        RescueIncident incident = incident(AnimalCategory.MAMMAL, "Park", 3, "");
        assertThrows(InvalidStatusException.class, () -> incident.updateStatus(IncidentStatus.RESCUED));
    }
}
