package com.wildliferescue.ui;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.InvalidAnimalTypeException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.filehandling.ActivityLogger;
import com.wildliferescue.filehandling.IncidentFileManager;
import com.wildliferescue.filehandling.TeamFileManager;
import com.wildliferescue.model.AnimalCategory;
import com.wildliferescue.model.AnimalCondition;
import com.wildliferescue.model.Equipment;
import com.wildliferescue.model.IncidentStatus;
import com.wildliferescue.model.Reporter;
import com.wildliferescue.model.RescueCoordinator;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;
import com.wildliferescue.model.TeamMember;
import com.wildliferescue.model.Zone;
import com.wildliferescue.service.IncidentManager;
import com.wildliferescue.service.PriorityCalculator;
import com.wildliferescue.service.TeamManager;
import com.wildliferescue.service.TeamMatcher;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class ConsoleMenu {

    private static final String INCIDENT_FILE = "data/incidents.csv";
    private static final String TEAM_FILE = "data/teams.csv";
    private static final String BATCH_FILE = "data/incoming_reports.csv";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String LINE = "--------------------------------------------------"
            + "--------------------------------------------------";
    private static final String DOUBLE_LINE = "============================================================";

    private final InputHelper input;
    private final IncidentManager incidentManager;
    private final TeamManager teamManager;
    private RescueCoordinator coordinator;

    public ConsoleMenu() {
        this.input = new InputHelper(new Scanner(System.in));
        this.incidentManager = new IncidentManager(new PriorityCalculator(), new IncidentFileManager(INCIDENT_FILE));
        this.teamManager = new TeamManager(new TeamMatcher(), new TeamFileManager(TEAM_FILE));
    }

    public void start() {
        System.out.println(DOUBLE_LINE);
        System.out.println("   URBAN WILDLIFE RESCUE COORDINATION SYSTEM");
        System.out.println(DOUBLE_LINE);
        try {
            loadData();
            signIn();
            runMenu();
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed.");
        } finally {
            ActivityLogger.info("System closed");
            System.out.println("Goodbye.");
        }
    }

    private void loadData() {
        try {
            List<String> teamProblems = teamManager.loadTeams();
            List<String> incidentProblems = incidentManager.loadIncidents();
            incidentManager.restoreAssignments(teamManager.getAllTeams());
            System.out.printf("Loaded %d team(s) and %d incident(s).%n",
                    teamManager.getAllTeams().size(), incidentManager.getAllIncidents().size());
            printProblems("teams.csv", teamProblems);
            printProblems("incidents.csv", incidentProblems);
        } catch (DataFileException e) {
            System.out.println("Error: " + e.getMessage() + " Starting with empty data.");
            ActivityLogger.warning(e.getMessage());
        }
    }

    private void printProblems(String file, List<String> problems) {
        if (!problems.isEmpty()) {
            System.out.println("Skipped invalid data in " + file + ":");
            for (String problem : problems) {
                System.out.println("  - " + problem);
            }
        }
    }

    private void signIn() {
        System.out.println("\nCoordinator sign in");
        while (coordinator == null) {
            try {
                coordinator = new RescueCoordinator(input.readText("Staff ID: "), input.readText("Name: "));
            } catch (RescueException e) {
                System.out.println("  " + e.getMessage());
            }
        }
        for (RescueTeam team : teamManager.getAllTeams()) {
            coordinator.registerTeam(team);
        }
        System.out.println("Welcome, " + coordinator.getName() + ".");
        ActivityLogger.info("Coordinator " + coordinator.getStaffId() + " signed in");
    }

    private void runMenu() {
        while (true) {
            printMenu();
            int choice = input.readInt("Select an option: ", 0, 12);
            System.out.println();
            switch (choice) {
                case 1:
                    reportIncident();
                    break;
                case 2:
                    viewIncidents();
                    break;
                case 3:
                    viewPendingIncidents();
                    break;
                case 4:
                    assignTeam();
                    break;
                case 5:
                    updateIncidentStatus();
                    break;
                case 6:
                    registerTeam();
                    break;
                case 7:
                    viewTeams();
                    break;
                case 8:
                    changeTeamAvailability();
                    break;
                case 9:
                    processIncomingReports();
                    break;
                case 10:
                    recalculatePriorities();
                    break;
                case 11:
                    searchTeamsForPending();
                    break;
                case 12:
                    generateReport();
                    break;
                default:
                    return;
            }
        }
    }

    private void printMenu() {
        System.out.println("\n" + LINE);
        System.out.println("MAIN MENU");
        System.out.println("  1. Report new incident");
        System.out.println("  2. View incidents");
        System.out.println("  3. View pending incidents (priority order)");
        System.out.println("  4. Assign rescue team to incident");
        System.out.println("  5. Update incident status");
        System.out.println("  6. Register rescue team");
        System.out.println("  7. View rescue teams");
        System.out.println("  8. Change team availability");
        System.out.println("  9. Process incoming report batch (concurrent)");
        System.out.println(" 10. Recalculate all priorities (concurrent)");
        System.out.println(" 11. Find teams for all pending incidents (concurrent)");
        System.out.println(" 12. Generate rescue report");
        System.out.println("  0. Exit");
    }

    private void reportIncident() {
        System.out.println("REPORT NEW INCIDENT");
        AnimalCategory type = readAnimalType();
        String species = input.readText("Species / description (e.g. pigeon): ");
        boolean trait = input.readYesNo(traitQuestion(type));
        AnimalCondition[] conditions = AnimalCondition.values();
        AnimalCondition condition = conditions[input.readChoice("Condition:", conditions)];
        String location = input.readText("Approximate location: ");
        Zone[] zones = Zone.values();
        Zone zone = zones[input.readChoice("Zone of the city:", zones)];
        int risk = input.readInt("Environmental risk 1-5 (1 = quiet garden, 5 = busy road / rooftop / water): ", 1, 5);
        int count = input.readInt("Number of animals involved: ", 1, 100);
        boolean danger = input.readYesNo("Is the animal in immediate danger?");
        List<String> equipment = new ArrayList<>();
        for (int index : input.readMultipleChoice("Special requirements:", Equipment.TYPES, true)) {
            equipment.add(Equipment.TYPES[index]);
        }

        System.out.println("Reporter contact details");
        String name = input.readText("  Name: ");
        String phone = input.readPhone("  Phone: ");
        String email = input.readOptionalEmail("  Email (optional): ");

        try {
            Reporter reporter = new Reporter(name, phone, email);
            RescueIncident incident = new RescueIncident(incidentManager.generateIncidentId(), type, species, trait,
                    condition, location, zone, risk, count, danger, joinText(equipment.toArray(), ";"), reporter);
            String id = incidentManager.reportIncident(incident);
            System.out.printf("%nIncident %s recorded. Priority: %s (score %d)%n",
                    id, incident.getPriorityLevel(), incident.getPriorityScore());
            List<RescueTeam> suitable = teamManager.findSuitableTeams(incident);
            System.out.println(suitable.isEmpty()
                    ? "No suitable team is free right now. The incident is pending assignment."
                    : suitable.size() + " suitable team(s) available. Best match: " + suitable.get(0).getTeamId()
                    + ". Use option 4 to assign a team.");
        } catch (RescueException e) {
            System.out.println("Incident not saved: " + e.getMessage());
            ActivityLogger.warning("Incident not saved - " + e.getMessage());
        }
    }

    private AnimalCategory readAnimalType() {
        while (true) {
            try {
                return AnimalCategory.fromString(input.readLine("Animal type (bird / reptile / mammal): "));
            } catch (InvalidAnimalTypeException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private String traitQuestion(AnimalCategory type) {
        switch (type) {
            case BIRD:
                return "Can the bird fly?";
            case REPTILE:
                return "Is the reptile venomous?";
            default:
                return "Is it a large mammal (e.g. deer, wild boar)?";
        }
    }

    private void viewIncidents() {
        List<RescueIncident> all = incidentManager.getAllIncidents();
        System.out.println("ALL INCIDENTS");
        printIncidentTable(all);
        if (all.isEmpty()) {
            return;
        }
        // Ask again until the ID is found or the user goes back
        while (true) {
            String id = input.readLine("\nEnter an incident ID for full details (or press Enter to go back): ");
            if (id.isEmpty()) {
                return;
            }
            try {
                printIncidentDetails(incidentManager.findById(id));
                return;
            } catch (RescueException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private void viewPendingIncidents() {
        System.out.println("PENDING INCIDENTS - highest priority first");
        printIncidentTable(incidentManager.getPendingIncidents());
    }

    private void printIncidentTable(List<RescueIncident> incidents) {
        if (incidents.isEmpty()) {
            System.out.println("No incidents to show.");
            return;
        }
        System.out.println(LINE);
        System.out.printf("%-9s %-22s %-10s %-20s %-8s %-9s %-5s %-19s %s%n",
                "ID", "Animal", "Condition", "Location", "Zone", "Priority", "Score", "Status", "Team");
        System.out.println(LINE);
        for (RescueIncident i : incidents) {
            System.out.printf("%-9s %-22s %-10s %-20s %-8s %-9s %-5d %-19s %s%n",
                    i.getIncidentId(),
                    shorten(i.getAnimal().getSpecies() + " (" + i.getAnimal().getCategory() + ")", 22),
                    i.getAnimal().getCondition(),
                    shorten(i.getLocation(), 20),
                    i.getZone(),
                    i.getPriorityLevel(),
                    i.getPriorityScore(),
                    i.getStatus(),
                    i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId());
        }
    }

    private void printIncidentDetails(RescueIncident i) {
        System.out.println(LINE);
        System.out.println("Incident ID       : " + i.getIncidentId());
        System.out.println("Animal            : " + i.getAnimal());
        System.out.println("Condition         : " + i.getAnimal().getCondition());
        System.out.println("Location          : " + i.getLocation() + ", " + i.getZone() + " zone (risk "
                + i.getEnvironmentalRisk() + "/5)");
        System.out.println("Number of animals : " + i.getNumberOfAnimals());
        System.out.println("Immediate danger  : " + (i.isImmediateDanger() ? "Yes" : "No"));
        System.out.println("Requirements      : " + (i.getSpecialRequirements().isEmpty()
                ? "None" : i.getSpecialRequirements().replace(";", ", ")));
        System.out.println("Reporter          : " + i.getReporter().getContactDetails());
        System.out.println("Reported at       : " + i.getReportedAt().format(TIME_FORMAT));
        System.out.println("Priority          : " + i.getPriorityLevel() + " (score " + i.getPriorityScore() + ")");
        System.out.println("Status            : " + i.getStatus());
        System.out.println("Assigned team     : " + (i.getAssignedTeamId() == null ? "None" : i.getAssignedTeamId()));
    }

    private void assignTeam() {
        System.out.println("ASSIGN RESCUE TEAM");
        List<RescueIncident> pending = incidentManager.getPendingIncidents();
        if (pending.isEmpty()) {
            System.out.println("There are no incidents waiting for a team.");
            return;
        }
        printIncidentTable(pending);
        RescueIncident incident = null;
        while (incident == null) {
            String incidentId = input.readLine("\nIncident ID to assign (Enter to cancel): ");
            if (incidentId.isEmpty()) {
                return;
            }
            try {
                incident = incidentManager.findById(incidentId);
                if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
                    System.out.println("Incident " + incident.getIncidentId() + " is already "
                            + incident.getStatus().getLabel().toLowerCase() + ".");
                    incident = null;
                }
            } catch (RescueException e) {
                System.out.println(e.getMessage());
            }
        }

        List<RescueTeam> suitable = teamManager.findSuitableTeams(incident);
        if (suitable.isEmpty()) {
            System.out.println("No suitable team is available. " + incident.getIncidentId()
                    + " stays in Pending Assignment.");
            ActivityLogger.info("No suitable team for " + incident.getIncidentId() + ", left pending");
            return;
        }
        System.out.println("\nSuitable teams for the " + incident.getZone()
                + " zone (same zone first, then least busy):");
        printTeamTable(suitable);
        System.out.println("Recommended: " + suitable.get(0).getTeamId());
        // The team checks its own rules; on failure the coordinator picks another team
        while (true) {
            String teamId = input.readLine("Team ID to assign (Enter to cancel): ");
            if (teamId.isEmpty()) {
                return;
            }
            try {
                RescueTeam team = teamManager.findById(teamId);
                incidentManager.assignTeam(incident.getIncidentId(), team);
                teamManager.saveTeams();
                System.out.println("Team " + team.getTeamId() + " assigned to " + incident.getIncidentId() + ".");
                return;
            } catch (DataFileException e) {
                System.out.println("Changes could not be saved: " + e.getMessage());
                ActivityLogger.warning(e.getMessage());
                return;
            } catch (RescueException e) {
                System.out.println("Assignment failed: " + e.getMessage());
                ActivityLogger.warning("Assignment failed - " + e.getMessage());
            }
        }
    }

    private void updateIncidentStatus() {
        System.out.println("UPDATE INCIDENT STATUS");
        RescueIncident incident = null;
        while (incident == null) {
            String incidentId = input.readLine("Incident ID (Enter to cancel): ");
            if (incidentId.isEmpty()) {
                return;
            }
            try {
                incident = incidentManager.findById(incidentId);
                // A closed incident cannot move to any other status
                if (incident.getStatus() == IncidentStatus.CLOSED) {
                    System.out.println("Incident " + incident.getIncidentId() + " is already closed.");
                    incident = null;
                }
            } catch (RescueException e) {
                System.out.println(e.getMessage());
            }
        }
        System.out.println("Current status: " + incident.getStatus());
        IncidentStatus[] options = {IncidentStatus.IN_PROGRESS, IncidentStatus.RESCUED, IncidentStatus.CLOSED};
        while (true) {
            IncidentStatus newStatus = options[input.readChoice("New status:", options)];
            try {
                incidentManager.updateStatus(incident.getIncidentId(), newStatus);
                teamManager.saveTeams();
                System.out.println(incident.getIncidentId() + " is now " + newStatus + ".");
                return;
            } catch (DataFileException e) {
                System.out.println("Changes could not be saved: " + e.getMessage());
                ActivityLogger.warning(e.getMessage());
                return;
            } catch (RescueException e) {
                System.out.println("Update failed: " + e.getMessage());
                ActivityLogger.warning("Status update failed - " + e.getMessage());
            }
        }
    }

    private void registerTeam() {
        System.out.println("REGISTER RESCUE TEAM");
        String teamId = teamManager.generateTeamId();
        System.out.println("New team ID: " + teamId);
        Zone[] zones = Zone.values();
        Zone zone = zones[input.readChoice("Base zone:", zones)];
        AnimalCategory[] allCategories = AnimalCategory.values();
        List<AnimalCategory> categories = new ArrayList<>();
        for (int index : input.readMultipleChoice("Animal categories handled:", allCategories, false)) {
            categories.add(allCategories[index]);
        }
        List<String> skills = new ArrayList<>();
        for (int index : input.readMultipleChoice("Rescue skills:", RescueTeam.SKILL_OPTIONS, false)) {
            skills.add(RescueTeam.SKILL_OPTIONS[index]);
        }
        List<String> equipment = new ArrayList<>();
        for (int index : input.readMultipleChoice("Available equipment:", Equipment.TYPES, true)) {
            equipment.add(Equipment.TYPES[index]);
        }
        int max = input.readInt("Maximum simultaneous incidents (1-" + RescueTeam.MAX_CAPACITY + "): ",
                1, RescueTeam.MAX_CAPACITY);
        int memberCount = input.readInt("Number of team members (1-10): ", 1, 10);

        try {
            RescueTeam team = new RescueTeam(teamId, zone, categories, skills, max);
            for (int i = 1; i <= memberCount; i++) {
                System.out.println("Member " + i);
                String name = input.readText("  Name: ");
                String phone = input.readPhone("  Phone: ");
                team.addMember(new TeamMember("M-" + teamId + "-" + i, name, phone));
            }
            for (int i = 0; i < equipment.size(); i++) {
                team.addEquipment(new Equipment("EQ-" + teamId + "-" + (i + 1), equipment.get(i)));
            }
            teamManager.registerTeam(team);
            coordinator.registerTeam(team);
            teamManager.saveTeams();
            System.out.println("Team " + teamId + " registered.");
            ActivityLogger.info("Team " + teamId + " registered in the " + zone + " zone");
        } catch (RescueException e) {
            System.out.println("Team not registered: " + e.getMessage());
            ActivityLogger.warning("Team not registered - " + e.getMessage());
        }
    }

    private void viewTeams() {
        System.out.println("RESCUE TEAMS");
        List<RescueTeam> teams = teamManager.getAllTeams();
        if (teams.isEmpty()) {
            System.out.println("No teams registered.");
            return;
        }
        printTeamTable(teams);
        for (RescueTeam team : teams) {
            System.out.println("\n" + team.getTeamId() + " - " + team.getStatus() + " - based in "
                    + team.getBaseZone() + " zone");
            List<String> active = new ArrayList<>();
            for (RescueIncident incident : team.getActiveIncidents()) {
                active.add(incident.getIncidentId());
            }
            System.out.println("  Members   : " + joinText(team.getMembers().toArray(), ", "));
            System.out.println("  Skills    : " + joinText(team.getSkills().toArray(), ", "));
            System.out.println("  Equipment : " + (team.getEquipment().isEmpty() ? "None"
                    : joinText(team.getEquipment().toArray(), ", ")));
            System.out.println("  Incidents : " + (active.isEmpty() ? "None" : joinText(active.toArray(), ", ")));
        }
    }

    private void printTeamTable(List<RescueTeam> teams) {
        System.out.println(LINE);
        System.out.printf("%-6s %-8s %-12s %-9s %-20s %-8s %s%n",
                "Team", "Zone", "Status", "Workload", "Animals", "Members", "Equipment");
        System.out.println(LINE);
        for (RescueTeam t : teams) {
            System.out.printf("%-6s %-8s %-12s %-9s %-20s %-8d %s%n",
                    t.getTeamId(),
                    t.getBaseZone(),
                    t.getStatus(),
                    t.getCurrentWorkload() + "/" + t.getMaxSimultaneousIncidents(),
                    joinText(t.getAnimalCategories().toArray(), ", "),
                    t.getMembers().size(),
                    shorten(joinText(t.getEquipment().toArray(), ", "), 36));
        }
    }

    private void changeTeamAvailability() {
        System.out.println("CHANGE TEAM AVAILABILITY");
        String teamId = input.readLine("Team ID (Enter to cancel): ");
        if (teamId.isEmpty()) {
            return;
        }
        try {
            boolean available = input.readYesNo("Mark team as available?");
            teamManager.setTeamAvailability(teamId, available);
            System.out.println("Team " + teamManager.findById(teamId).getTeamId() + " is now "
                    + teamManager.findById(teamId).getStatus() + ".");
        } catch (RescueException e) {
            System.out.println("Update failed: " + e.getMessage());
            ActivityLogger.warning("Availability change failed - " + e.getMessage());
        }
    }

    private void processIncomingReports() {
        System.out.println("PROCESS INCOMING REPORT BATCH");
        String file = input.readLine("Batch file path (Enter for " + BATCH_FILE + "): ");
        if (file.isEmpty()) {
            file = BATCH_FILE;
        }
        try {
            String[] results = incidentManager.processIncomingReports(file);
            if (results.length == 0) {
                System.out.println("No reports found in " + file + ".");
                return;
            }
            for (String result : results) {
                System.out.println(result);
            }
        } catch (DataFileException e) {
            System.out.println("Error: " + e.getMessage());
            ActivityLogger.warning(e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Processing was interrupted.");
        }
    }

    private void recalculatePriorities() {
        System.out.println("RECALCULATE PRIORITIES");
        List<RescueIncident> open = incidentManager.getOpenIncidents();
        if (open.isEmpty()) {
            System.out.println("No open incidents.");
            return;
        }
        try {
            for (String result : incidentManager.assessPrioritiesConcurrently(open)) {
                System.out.println(result);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Recalculation was interrupted.");
        }
    }

    private void searchTeamsForPending() {
        System.out.println("FIND TEAMS FOR PENDING INCIDENTS");
        List<RescueIncident> pending = incidentManager.getPendingIncidents();
        if (pending.isEmpty()) {
            System.out.println("There are no pending incidents.");
            return;
        }
        try {
            List<List<RescueTeam>> results = teamManager.searchConcurrently(pending);
            for (int i = 0; i < pending.size(); i++) {
                RescueIncident incident = pending.get(i);
                List<String> teamIds = new ArrayList<>();
                for (RescueTeam team : results.get(i)) {
                    teamIds.add(team.getTeamId());
                }
                System.out.printf("%-9s %-9s %-24s -> %s%n", incident.getIncidentId(), incident.getPriorityLevel(),
                        shorten(incident.getAnimal().getSpecies(), 24),
                        teamIds.isEmpty() ? "no suitable team (stays pending)" : joinText(teamIds.toArray(), ", "));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Search was interrupted.");
        }
    }

    private void generateReport() {
        System.out.println("GENERATE RESCUE REPORT");
        LocalDate from = null;
        LocalDate to = null;
        boolean valid = false;
        while (!valid) {
            String fromText = input.readLine("From date (yyyy-MM-dd, Enter for all dates): ");
            if (fromText.isEmpty()) {
                from = null;
                to = null;
                valid = true;
                continue;
            }
            String toText = input.readLine("To date (yyyy-MM-dd): ");
            try {
                from = LocalDate.parse(fromText);
                to = LocalDate.parse(toText);
                if (to.isBefore(from)) {
                    System.out.println("The end date is before the start date.");
                } else {
                    valid = true;
                }
            } catch (DateTimeParseException e) {
                System.out.println("Dates must be written like 2026-12-01.");
            }
        }

        List<RescueIncident> selected = incidentManager.getIncidentsBetween(from, to);
        if (selected.isEmpty()) {
            System.out.println("No incidents were reported in that period.");
            return;
        }
        String period = from == null ? "all dates" : from + " to " + to;
        List<String> report = incidentManager.generateReport(selected, period);
        for (String line : report) {
            System.out.println(line);
        }
        try {
            System.out.println("Report saved to " + incidentManager.saveReport(report));
        } catch (DataFileException e) {
            System.out.println("Report could not be saved: " + e.getMessage());
            ActivityLogger.warning(e.getMessage());
        }
    }

    // Joins the items of a list into one line, e.g. "Ladder, Catch Net"
    private static String joinText(Object[] items, String separator) {
        String text = "";
        for (Object item : items) {
            text += (text.isEmpty() ? "" : separator) + item;
        }
        return text;
    }

    private static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
