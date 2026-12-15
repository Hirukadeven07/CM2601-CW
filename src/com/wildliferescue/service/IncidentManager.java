package com.wildliferescue.service;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.DuplicateIncidentException;
import com.wildliferescue.exception.IncidentNotFoundException;
import com.wildliferescue.exception.InvalidStatusException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.filehandling.ActivityLogger;
import com.wildliferescue.filehandling.IncidentFileManager;
import com.wildliferescue.model.IncidentStatus;
import com.wildliferescue.model.PriorityLevel;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

public class IncidentManager {

    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String LINE = "------------------------------------------------------------"
            + "------------------------------";

    // Shared by the worker threads, so every method that touches them is synchronized
    private final Map<String, RescueIncident> incidents = new TreeMap<>();
    private final PriorityQueue<RescueIncident> pendingQueue = new PriorityQueue<>();
    private final PriorityCalculator priorityCalculator;
    private final IncidentFileManager fileManager;
    // Thread-safe counter, so two threads never get the same incident ID
    private final AtomicInteger idCounter = new AtomicInteger(0);

    public IncidentManager(PriorityCalculator priorityCalculator, IncidentFileManager fileManager) {
        this.priorityCalculator = priorityCalculator;
        this.fileManager = fileManager;
    }

    // Returns the rows that could not be loaded
    public List<String> loadIncidents() throws DataFileException {
        List<RescueIncident> loaded = fileManager.loadAll();
        List<String> problems = fileManager.getLoadErrors();
        for (RescueIncident incident : loaded) {
            try {
                addIncident(incident);
                updateIdCounter(incident.getIncidentId());
            } catch (DuplicateIncidentException e) {
                problems.add(e.getMessage());
            }
        }
        ActivityLogger.info("Loaded " + incidents.size() + " incident(s)");
        for (String problem : problems) {
            ActivityLogger.warning("Skipped incident row: " + problem);
        }
        return problems;
    }

    // Links saved assignments back to their team objects
    public synchronized void restoreAssignments(List<RescueTeam> teams) {
        for (RescueIncident incident : incidents.values()) {
            String teamId = incident.getAssignedTeamId();
            if (teamId == null || !incident.getStatus().isActive()) {
                continue;
            }
            for (RescueTeam team : teams) {
                if (team.getTeamId().equalsIgnoreCase(teamId)) {
                    team.restoreIncident(incident);
                }
            }
        }
        for (RescueTeam team : teams) {
            team.refreshStatus();
        }
    }

    public synchronized String generateIncidentId() {
        String id;
        do {
            id = String.format("INC-%04d", idCounter.incrementAndGet());
        } while (incidents.containsKey(id));
        return id;
    }

    public String reportIncident(RescueIncident incident) throws RescueException {
        priorityCalculator.assess(incident);
        addIncident(incident);
        saveIncidents();
        ActivityLogger.info("Incident " + incident.getIncidentId() + " reported - " + incident.getPriorityLevel()
                + " (score " + incident.getPriorityScore() + ")");
        return incident.getIncidentId();
    }

    public synchronized RescueIncident findById(String incidentId) throws IncidentNotFoundException {
        RescueIncident incident = null;
        if (incidentId != null) {
            incident = incidents.get(incidentId.trim().toUpperCase());
        }
        if (incident == null) {
            throw new IncidentNotFoundException("No incident found with ID '" + incidentId + "'.");
        }
        return incident;
    }

    public synchronized void assignTeam(String incidentId, RescueTeam team) throws RescueException {
        RescueIncident incident = findById(incidentId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStatusException("Incident " + incident.getIncidentId() + " is already "
                    + incident.getStatus().getLabel().toLowerCase() + ".");
        }
        team.assignIncident(incident);
        pendingQueue.remove(incident);
        saveIncidents();
        ActivityLogger.info("Team " + team.getTeamId() + " assigned to " + incident.getIncidentId());
    }

    public synchronized void updateStatus(String incidentId, IncidentStatus newStatus) throws RescueException {
        RescueIncident incident = findById(incidentId);
        if (newStatus == IncidentStatus.ASSIGNED) {
            throw new InvalidStatusException("Use the assign team option to assign an incident.");
        }
        incident.updateStatus(newStatus);
        if (newStatus.isCompleted()) {
            pendingQueue.remove(incident);
            if (incident.getAssignedTeam() != null) {
                incident.getAssignedTeam().completeIncident(incident);
            }
        }
        saveIncidents();
        ActivityLogger.info("Incident " + incident.getIncidentId() + " status changed to " + newStatus);
    }

    // A copy of the queue is emptied with poll(), so the list comes out highest priority first
    public synchronized List<RescueIncident> getPendingIncidents() {
        PriorityQueue<RescueIncident> copy = new PriorityQueue<>(pendingQueue);
        List<RescueIncident> pending = new ArrayList<>();
        while (!copy.isEmpty()) {
            pending.add(copy.poll());
        }
        return pending;
    }

    // TreeMap keeps the incidents sorted by ID
    public synchronized List<RescueIncident> getAllIncidents() {
        return new ArrayList<>(incidents.values());
    }

    public synchronized List<RescueIncident> getOpenIncidents() {
        List<RescueIncident> open = new ArrayList<>();
        for (RescueIncident incident : incidents.values()) {
            if (!incident.getStatus().isCompleted()) {
                open.add(incident);
            }
        }
        return open;
    }

    // One thread per incident; each thread writes only its own slot of the results array
    public String[] assessPrioritiesConcurrently(List<RescueIncident> toAssess) throws InterruptedException {
        String[] results = new String[toAssess.size()];
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < toAssess.size(); i++) {
            RescueIncident incident = toAssess.get(i);
            int slot = i;
            Thread thread = new Thread(() -> results[slot] = assessOne(incident), "priority-" + (i + 1));
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        rebuildPendingQueue();
        try {
            saveIncidents();
        } catch (DataFileException e) {
            ActivityLogger.warning(e.getMessage());
        }
        return results;
    }

    private String assessOne(RescueIncident incident) {
        String thread = Thread.currentThread().getName();
        try {
            priorityCalculator.assess(incident);
            ActivityLogger.info("Priority of " + incident.getIncidentId() + " recalculated - "
                    + incident.getPriorityLevel() + " (score " + incident.getPriorityScore() + ")");
            return String.format("[%s] %s -> %s (%d)", thread, incident.getIncidentId(),
                    incident.getPriorityLevel().getLabel(), incident.getPriorityScore());
        } catch (RescueException e) {
            return String.format("[%s] %s failed - %s", thread, incident.getIncidentId(), e.getMessage());
        }
    }

    // One thread per line of the batch file
    public String[] processIncomingReports(String batchFile) throws DataFileException, InterruptedException {
        List<String> lines = fileManager.readDataLines(batchFile);
        String[] results = new String[lines.size()];
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int slot = i;
            Thread thread = new Thread(() -> results[slot] = processReportLine(line, slot + 1), "report-" + (i + 1));
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        saveIncidents();
        return results;
    }

    private String processReportLine(String line, int rowNumber) {
        String thread = Thread.currentThread().getName();
        try {
            String[] row = fileManager.checkIncomingReport(line);
            RescueIncident incident = fileManager.createIncomingIncident(row, generateIncidentId());
            priorityCalculator.assess(incident);
            addIncident(incident);
            ActivityLogger.info("Batch row " + rowNumber + " accepted as " + incident.getIncidentId());
            return String.format("[%s] Row %d accepted as %s - %s %s, %s priority", thread, rowNumber,
                    incident.getIncidentId(), incident.getAnimal().getCondition().getLabel().toLowerCase(),
                    incident.getAnimal().getSpecies(), incident.getPriorityLevel().getLabel());
        } catch (RescueException e) {
            ActivityLogger.warning("Batch row " + rowNumber + " rejected - " + e.getMessage());
            return String.format("[%s] Row %d rejected - %s", thread, rowNumber, e.getMessage());
        }
    }

    // A null date means no limit on that side
    public synchronized List<RescueIncident> getIncidentsBetween(LocalDate from, LocalDate to) {
        List<RescueIncident> found = new ArrayList<>();
        for (RescueIncident incident : incidents.values()) {
            LocalDate day = incident.getReportedAt().toLocalDate();
            if ((from == null || !day.isBefore(from)) && (to == null || !day.isAfter(to))) {
                found.add(incident);
            }
        }
        return found;
    }

    // The report is kept as a list of lines so it can be printed and written to a file
    public List<String> generateReport(List<RescueIncident> selected, String period) {
        PriorityQueue<RescueIncident> pendingOrder = new PriorityQueue<>();
        List<RescueIncident> active = new ArrayList<>();
        List<RescueIncident> completed = new ArrayList<>();
        int[] byStatus = new int[IncidentStatus.values().length];
        int[] byPriority = new int[PriorityLevel.values().length];
        Map<String, Integer> byTeam = new TreeMap<>();
        for (RescueIncident incident : selected) {
            IncidentStatus status = incident.getStatus();
            if (status == IncidentStatus.PENDING_ASSIGNMENT) {
                pendingOrder.add(incident);
            } else if (status.isActive()) {
                active.add(incident);
            } else if (status.isCompleted()) {
                completed.add(incident);
            }
            byStatus[status.ordinal()]++;
            byPriority[incident.getPriorityLevel().ordinal()]++;
            String team = incident.getAssignedTeamId() == null ? "Not assigned" : incident.getAssignedTeamId();
            byTeam.put(team, byTeam.getOrDefault(team, 0) + 1);
        }
        List<RescueIncident> pending = new ArrayList<>();
        while (!pendingOrder.isEmpty()) {
            pending.add(pendingOrder.poll());
        }

        List<String> report = new ArrayList<>();
        report.add("URBAN WILDLIFE RESCUE - INCIDENT REPORT");
        report.add("Generated: " + LocalDateTime.now().format(DISPLAY_TIME) + " | Period: " + period);
        report.add(LINE);
        report.add("Total incidents: " + selected.size());
        String line = "By status:";
        for (IncidentStatus status : IncidentStatus.values()) {
            line += " " + status.getLabel() + " " + byStatus[status.ordinal()] + " |";
        }
        report.add(line.substring(0, line.length() - 2));
        line = "By priority:";
        for (PriorityLevel level : PriorityLevel.values()) {
            line += " " + level.getLabel() + " " + byPriority[level.ordinal()] + " |";
        }
        report.add(line.substring(0, line.length() - 2));
        line = "By team:";
        for (Map.Entry<String, Integer> entry : byTeam.entrySet()) {
            line += " " + entry.getKey() + " " + entry.getValue() + " |";
        }
        report.add(line.substring(0, line.length() - 2));
        addSection(report, "PENDING INCIDENTS (highest priority first)", pending);
        addSection(report, "ACTIVE INCIDENTS", active);
        addSection(report, "COMPLETED INCIDENTS (rescued or closed)", completed);
        return report;
    }

    private void addSection(List<String> report, String title, List<RescueIncident> list) {
        report.add("");
        report.add(title);
        report.add(LINE);
        if (list.isEmpty()) {
            report.add("None");
            return;
        }
        report.add(String.format("%-9s %-9s %-5s %-22s %-28s %-6s %s",
                "ID", "Priority", "Score", "Animal", "Location", "Team", "Reported"));
        for (RescueIncident i : list) {
            report.add(String.format("%-9s %-9s %-5d %-22s %-28s %-6s %s",
                    i.getIncidentId(), i.getPriorityLevel().getLabel(), i.getPriorityScore(),
                    shorten(i.getAnimal().getSpecies() + " (" + i.getAnimal().getCategory().getLabel() + ")", 22),
                    shorten(i.getLocation(), 28),
                    i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId(),
                    i.getReportedAt().format(DISPLAY_TIME)));
        }
    }

    public String saveReport(List<String> report) throws DataFileException {
        String fileName = "rescue_report_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        String path = fileManager.saveReport(report, fileName);
        ActivityLogger.info("Report saved to " + path);
        return path;
    }

    private synchronized void addIncident(RescueIncident incident) throws DuplicateIncidentException {
        String key = incident.getIncidentId().toUpperCase();
        if (incidents.containsKey(key)) {
            throw new DuplicateIncidentException("Duplicate incident ID " + incident.getIncidentId() + ".");
        }
        incidents.put(key, incident);
        if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
            pendingQueue.add(incident);
        }
    }

    // Scores may have changed so the queue order must be rebuilt
    private synchronized void rebuildPendingQueue() {
        pendingQueue.clear();
        for (RescueIncident incident : incidents.values()) {
            if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
                pendingQueue.add(incident);
            }
        }
    }

    private void updateIdCounter(String incidentId) {
        if (incidentId.matches("INC-\\d+")) {
            int number = Integer.parseInt(incidentId.substring(4));
            if (number > idCounter.get()) {
                idCounter.set(number);
            }
        }
    }

    private synchronized void saveIncidents() throws DataFileException {
        fileManager.saveAll(getAllIncidents());
    }

    private static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
