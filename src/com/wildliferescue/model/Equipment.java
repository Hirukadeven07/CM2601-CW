package com.wildliferescue.model;

import java.util.List;
import java.util.Objects;

public class Equipment {

    // Equipment the organisation works with
    public static final List<String> TYPES = List.of(
            "Climbing Equipment", "Animal Carrier", "Ladder", "Catch Net",
            "Protective Gloves", "Snake Hook", "Rescue Boat", "Tranquilliser Kit");

    private final String equipmentId;
    private final String name;

    public Equipment(String equipmentId, String name) {
        this.equipmentId = equipmentId;
        this.name = name.trim();
    }

    public String getEquipmentId() {
        return equipmentId;
    }

    public String getName() {
        return name;
    }

    // Two items match if they are the same kind of equipment
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Equipment)) {
            return false;
        }
        return name.equalsIgnoreCase(((Equipment) other).name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name.toLowerCase());
    }

    @Override
    public String toString() {
        return name;
    }
}
