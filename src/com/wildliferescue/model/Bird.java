package com.wildliferescue.model;

public class Bird extends Animal {

    private boolean canFly;

    public Bird(String species, AnimalCondition condition, boolean canFly) {
        super(species, condition);
        this.canFly = canFly;
    }

    @Override
    public AnimalCategory getCategory() {
        return AnimalCategory.BIRD;
    }

    // A grounded bird is easy prey
    @Override
    public int getVulnerabilityScore() {
        return canFly ? 4 : 8;
    }

    @Override
    public String getRequiredSkill() {
        return "Bird Handling";
    }

    @Override
    public boolean hasSpecialTrait() {
        return canFly;
    }

    @Override
    public String getTraitDescription() {
        return canFly ? "can fly" : "cannot fly";
    }
}
