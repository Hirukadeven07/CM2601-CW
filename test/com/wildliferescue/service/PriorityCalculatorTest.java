package com.wildliferescue.service;

import com.wildliferescue.exception.InvalidPriorityException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.PriorityLevel;
import com.wildliferescue.model.Reporter;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.Zone;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PriorityCalculatorTest {

    private final PriorityCalculator calculator = new PriorityCalculator();

    private RescueIncident incident(AnimalCategory type, boolean trait, AnimalCondition condition,
                                    int risk, int animals, boolean danger) throws RescueException {
        Reporter reporter = new Reporter("Kamal Perera", "0771234567", "");
        return new RescueIncident("INC-0001", type, "", trait, condition, "Galle Face Green", Zone.CENTRAL,
                risk, animals, danger, "", reporter);
    }

    @Test
    void injuredBirdInDangerIsCritical() throws RescueException {
        // 30 + 30 + 2 x 2 + 5 x 4 + 8 = 92
        RescueIncident incident = incident(AnimalCategory.BIRD, false, AnimalCondition.INJURED, 5, 2, true);
        calculator.assess(incident);
        assertEquals(92, incident.getPriorityScore());
        assertEquals(PriorityLevel.CRITICAL, incident.getPriorityLevel());
    }

    @Test
    void displacedReptileIsLow() throws RescueException {
        // 10 + 0 + 1 x 2 + 1 x 4 + 3 = 19
        RescueIncident incident = incident(AnimalCategory.REPTILE, false, AnimalCondition.DISPLACED, 1, 1, false);
        calculator.assess(incident);
        assertEquals(19, incident.getPriorityScore());
        assertEquals(PriorityLevel.LOW, incident.getPriorityLevel());
    }

    @Test
    void animalCountStopsAtTen() throws RescueException {
        RescueIncident ten = incident(AnimalCategory.MAMMAL, false, AnimalCondition.TRAPPED, 3, 10, false);
        RescueIncident twenty = incident(AnimalCategory.MAMMAL, false, AnimalCondition.TRAPPED, 3, 20, false);
        assertEquals(calculator.calculateScore(ten), calculator.calculateScore(twenty));
    }

    @Test
    void scoresAreClassifiedAtTheThresholds() throws InvalidPriorityException {
        assertEquals(PriorityLevel.CRITICAL, calculator.classify(75));
        assertEquals(PriorityLevel.HIGH, calculator.classify(74));
        assertEquals(PriorityLevel.HIGH, calculator.classify(55));
        assertEquals(PriorityLevel.MEDIUM, calculator.classify(54));
        assertEquals(PriorityLevel.MEDIUM, calculator.classify(35));
        assertEquals(PriorityLevel.LOW, calculator.classify(34));
    }

    @Test
    void negativeScoreIsRejected() {
        assertThrows(InvalidPriorityException.class, () -> calculator.classify(-1));
    }
}
