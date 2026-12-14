package com.wildliferescue.model;

public class Mammal extends Animal {

    private boolean largeSize;

    public Mammal(String species, AnimalCondition condition, boolean largeSize) {
        super(species, condition);
        this.largeSize = largeSize;
    }

    @Override
    public AnimalCategory getCategory() {
        return AnimalCategory.MAMMAL;
    }

    @Override
    public int getVulnerabilityScore() {
        return largeSize ? 7 : 5;
    }

    @Override
    public String getRequiredSkill() {
        return largeSize ? "Large Mammal Handling" : "Mammal Handling";
    }

    @Override
    public boolean hasSpecialTrait() {
        return largeSize;
    }

    @Override
    public String getTraitDescription() {
        return largeSize ? "large" : "small/medium";
    }
}
