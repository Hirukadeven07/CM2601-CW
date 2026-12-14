package com.wildliferescue.model;

public class Reptile extends Animal {

    private boolean venomous;

    public Reptile(String species, AnimalCondition condition, boolean venomous) {
        super(species, condition);
        this.venomous = venomous;
    }

    @Override
    public AnimalCategory getCategory() {
        return AnimalCategory.REPTILE;
    }

    // Venomous reptiles are also a risk to the public
    @Override
    public int getVulnerabilityScore() {
        return venomous ? 6 : 3;
    }

    @Override
    public String getRequiredSkill() {
        return venomous ? "Venomous Reptile Handling" : "Reptile Handling";
    }

    @Override
    public boolean hasSpecialTrait() {
        return venomous;
    }

    @Override
    public String getTraitDescription() {
        return venomous ? "venomous" : "non-venomous";
    }
}
