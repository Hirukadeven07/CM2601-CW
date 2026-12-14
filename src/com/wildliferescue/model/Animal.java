package com.wildliferescue.model;

// Base type for every reported animal
public abstract class Animal {

    protected String species;
    protected AnimalCondition condition;

    public Animal(String species, AnimalCondition condition) {
        this.species = species;
        this.condition = condition;
    }

    public String getSpecies() {
        return species;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    public abstract AnimalCategory getCategory();

    // Extra points added to the priority score
    public abstract int getVulnerabilityScore();

    // Skill a team needs to handle this animal
    public abstract String getRequiredSkill();

    // Bird: can fly, Reptile: venomous, Mammal: large
    public abstract boolean hasSpecialTrait();

    public abstract String getTraitDescription();

    @Override
    public String toString() {
        return species + " (" + getCategory().getLabel() + ", " + getTraitDescription() + ")";
    }
}
