package com.wildliferescue.model;

import com.wildliferescue.exception.InvalidTeamException;
import com.wildliferescue.exception.MissingEquipmentException;
import com.wildliferescue.exception.TeamUnavailableException;

import java.util.ArrayList;
import java.util.List;

public class RescueTeam implements CsvSerializable, Comparable<RescueTeam> {

    // Skills a team can be registered with
    public static final String[] SKILL_OPTIONS = {
            "Bird Handling", "Reptile Handling", "Venomous Reptile Handling", "Mammal Handling",
            "Large Mammal Handling", "Rooftop Rescue", "Water Rescue", "Veterinary First Aid"};

    public static final int MAX_CAPACITY = 5;

    private final String teamId;
    private final Zone baseZone;
    private final List<AnimalCategory> animalCategories;
    private final List<String> skills;
    private final List<TeamMember> members = new ArrayList<>();
    private final List<Equipment> equipment = new ArrayList<>();
    private final List<RescueIncident> activeIncidents = new ArrayList<>();
    private TeamStatus status;
    private final int maxSimultaneousIncidents;

    public RescueTeam(String teamId, Zone baseZone, List<AnimalCategory> animalCategories, List<String> skills,
                      int maxSimultaneousIncidents) throws InvalidTeamException {
        if (teamId == null || !teamId.trim().matches("[A-Za-z0-9-]+")) {
            throw new InvalidTeamException("Invalid team ID '" + teamId + "'.");
        }
        if (baseZone == null) {
            throw new InvalidTeamException("Team " + teamId + " must have a base zone.");
        }
        if (animalCategories == null || animalCategories.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must handle at least one animal category.");
        }
        if (skills == null || skills.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " must have at least one rescue skill.");
        }
        if (maxSimultaneousIncidents < 1 || maxSimultaneousIncidents > MAX_CAPACITY) {
            throw new InvalidTeamException("Maximum incidents for team " + teamId
                    + " must be between 1 and " + MAX_CAPACITY + ".");
        }
        this.teamId = teamId.trim();
        this.baseZone = baseZone;
        this.animalCategories = new ArrayList<>(animalCategories);
        this.skills = new ArrayList<>(skills);
        this.maxSimultaneousIncidents = maxSimultaneousIncidents;
        this.status = TeamStatus.AVAILABLE;
    }

    public static boolean isKnownSkill(String skill) {
        for (String option : SKILL_OPTIONS) {
            if (option.equalsIgnoreCase(skill)) {
                return true;
            }
        }
        return false;
    }

    // Aggregation: members and equipment are created outside and passed in
    public void addMember(TeamMember member) {
        members.add(member);
    }

    public void addEquipment(Equipment item) {
        if (!ownsEquipment(item.getName())) {
            equipment.add(item);
        }
    }

    public boolean isBasedIn(Zone zone) {
        return baseZone == zone;
    }

    public boolean canHandle(AnimalCategory category) {
        return animalCategories.contains(category);
    }

    public boolean hasSkill(String skill) {
        for (String s : skills) {
            if (s.equalsIgnoreCase(skill)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasEquipment(List<Equipment> required) {
        return getMissingEquipment(required).isEmpty();
    }

    public List<Equipment> getMissingEquipment(List<Equipment> required) {
        List<Equipment> missing = new ArrayList<>();
        for (Equipment item : required) {
            if (!ownsEquipment(item.getName())) {
                missing.add(item);
            }
        }
        return missing;
    }

    private boolean ownsEquipment(String name) {
        for (Equipment item : equipment) {
            if (item.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public synchronized boolean isAvailable() {
        return status != TeamStatus.UNAVAILABLE && activeIncidents.size() < maxSimultaneousIncidents;
    }

    public synchronized int getCurrentWorkload() {
        return activeIncidents.size();
    }

    // The team checks its own rules before taking an incident
    public synchronized void assignIncident(RescueIncident incident)
            throws TeamUnavailableException, InvalidTeamException, MissingEquipmentException {
        if (status == TeamStatus.UNAVAILABLE) {
            throw new TeamUnavailableException("Team " + teamId + " is unavailable.");
        }
        if (activeIncidents.size() >= maxSimultaneousIncidents) {
            throw new TeamUnavailableException("Team " + teamId + " is already handling "
                    + maxSimultaneousIncidents + " incident(s).");
        }
        Animal animal = incident.getAnimal();
        if (!canHandle(animal.getCategory())) {
            throw new InvalidTeamException("Team " + teamId + " does not handle "
                    + animal.getCategory().getLabel().toLowerCase() + "s.");
        }
        if (!hasSkill(animal.getRequiredSkill())) {
            throw new InvalidTeamException("Team " + teamId + " lacks the skill: " + animal.getRequiredSkill() + ".");
        }
        List<Equipment> missing = getMissingEquipment(incident.getRequiredEquipment());
        if (!missing.isEmpty()) {
            throw new MissingEquipmentException("Team " + teamId + " is missing equipment: " + missing + ".");
        }
        activeIncidents.add(incident);
        // keep the association consistent on both sides
        incident.setAssignedTeam(this);
        status = TeamStatus.ASSIGNED;
    }

    // Relinks an incident that was already assigned before the last shutdown
    public synchronized void restoreIncident(RescueIncident incident) {
        if (!activeIncidents.contains(incident)) {
            activeIncidents.add(incident);
            incident.linkTeam(this);
        }
        refreshStatus();
    }

    public synchronized void completeIncident(RescueIncident incident) {
        activeIncidents.remove(incident);
        refreshStatus();
    }

    public synchronized void refreshStatus() {
        if (status == TeamStatus.UNAVAILABLE) {
            return;
        }
        status = activeIncidents.isEmpty() ? TeamStatus.AVAILABLE : TeamStatus.ASSIGNED;
    }

    public synchronized void setAvailability(boolean available) throws InvalidTeamException {
        if (!available && !activeIncidents.isEmpty()) {
            throw new InvalidTeamException("Team " + teamId + " still has "
                    + activeIncidents.size() + " active incident(s).");
        }
        status = available ? TeamStatus.AVAILABLE : TeamStatus.UNAVAILABLE;
        refreshStatus();
    }

    // Used only when loading saved records
    public synchronized void restoreStatus(TeamStatus savedStatus) {
        this.status = savedStatus;
    }

    // Less busy teams come first, then by team ID
    @Override
    public int compareTo(RescueTeam other) {
        int byWorkload = Integer.compare(getCurrentWorkload(), other.getCurrentWorkload());
        if (byWorkload != 0) {
            return byWorkload;
        }
        return teamId.compareTo(other.teamId);
    }

    @Override
    public synchronized String toCsv() {
        String categories = "";
        for (AnimalCategory category : animalCategories) {
            categories += (categories.isEmpty() ? "" : ";") + category.name();
        }
        String skillText = "";
        for (String skill : skills) {
            skillText += (skillText.isEmpty() ? "" : ";") + skill;
        }
        String equipmentText = "";
        for (Equipment item : equipment) {
            equipmentText += (equipmentText.isEmpty() ? "" : ";") + item.getEquipmentId() + ":" + item.getName();
        }
        String memberText = "";
        for (TeamMember member : members) {
            memberText += (memberText.isEmpty() ? "" : ";")
                    + member.getMemberId() + ":" + member.getName() + ":" + member.getPhone();
        }
        return teamId + DELIMITER + baseZone.name() + DELIMITER + categories + DELIMITER + skillText
                + DELIMITER + equipmentText + DELIMITER + memberText + DELIMITER + status.name()
                + DELIMITER + maxSimultaneousIncidents;
    }

    public String getTeamId() {
        return teamId;
    }

    public Zone getBaseZone() {
        return baseZone;
    }

    // Getters return copies so the lists cannot be changed from outside
    public List<AnimalCategory> getAnimalCategories() {
        return new ArrayList<>(animalCategories);
    }

    public List<String> getSkills() {
        return new ArrayList<>(skills);
    }

    public List<TeamMember> getMembers() {
        return new ArrayList<>(members);
    }

    public List<Equipment> getEquipment() {
        return new ArrayList<>(equipment);
    }

    public synchronized List<RescueIncident> getActiveIncidents() {
        return new ArrayList<>(activeIncidents);
    }

    public synchronized TeamStatus getStatus() {
        return status;
    }

    public int getMaxSimultaneousIncidents() {
        return maxSimultaneousIncidents;
    }
}
