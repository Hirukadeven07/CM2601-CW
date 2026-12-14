package com.wildliferescue.service;

import com.wildliferescue.exception.InvalidPriorityException;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.PriorityLevel;
import com.wildliferescue.model.RescueIncident;

public class PriorityCalculator {

    private static final int CRITICAL_THRESHOLD = 75;
    private static final int HIGH_THRESHOLD = 55;
    private static final int MEDIUM_THRESHOLD = 35;

    public void assess(RescueIncident incident) throws InvalidPriorityException {
        int score = calculateScore(incident);
        incident.setPriority(score, classify(score));
    }

    // Condition + danger + number of animals + location risk + animal vulnerability
    public int calculateScore(RescueIncident incident) {
        int score = conditionWeight(incident.getAnimal().getCondition());
        if (incident.isImmediateDanger()) {
            score += 30;
        }
        score += Math.min(incident.getNumberOfAnimals(), 10) * 2;
        score += incident.getEnvironmentalRisk() * 4;
        score += incident.getAnimal().getVulnerabilityScore();
        return score;
    }

    public PriorityLevel classify(int score) throws InvalidPriorityException {
        if (score < 0) {
            throw new InvalidPriorityException("Priority score cannot be negative: " + score);
        }
        if (score >= CRITICAL_THRESHOLD) {
            return PriorityLevel.CRITICAL;
        }
        if (score >= HIGH_THRESHOLD) {
            return PriorityLevel.HIGH;
        }
        if (score >= MEDIUM_THRESHOLD) {
            return PriorityLevel.MEDIUM;
        }
        return PriorityLevel.LOW;
    }

    private int conditionWeight(AnimalCondition condition) {
        switch (condition) {
            case INJURED:
                return 30;
            case TRAPPED:
                return 25;
            case ABANDONED:
                return 20;
            default:
                return 10;
        }
    }
}
