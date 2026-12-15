package com.wildliferescue.model;

public class Equipment {

    // Equipment the organisation works with
    public static final String[] TYPES = {
            "Climbing Equipment", "Animal Carrier", "Ladder", "Catch Net",
            "Protective Gloves", "Snake Hook", "Rescue Boat", "Tranquilliser Kit"};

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

    @Override
    public String toString() {
        return name;
    }
}
