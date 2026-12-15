package com.wildliferescue.service;

import com.wildliferescue.exception.DataFileException;
import com.wildliferescue.exception.DuplicateIncidentException;
import com.wildliferescue.exception.IncidentNotFoundException;
import com.wildliferescue.exception.InvalidStatusException;
import com.wildliferescue.exception.RescueException;
import com.wildliferescue.filehandling.ActivityLogger;
import com.wildliferescue.filehandling.IncidentFileManager;
import com.wildliferescue.model.IncidentStatus;
import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class IncidentManager {

    private static final int WORKER_THREADS = 4;
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final PriorityBlockingQueue<RescueIncident> pendingQueue = new PriorityBlockingQueue<>();
    private final ExecutorService executor;
    private final PriorityCalculator priorityCalculator;
    private final IncidentFileManager fileManager;
    private final AtomicInteger idCounter = new AtomicInteger(0);

    public IncidentManager(PriorityCalculator priorityCalculator, IncidentFileManager fileManager) {
        this.priorityCalculator = priorityCalculator;
        this.fileManager = fileManager;
        AtomicInteger threadCount = new AtomicInteger(1);
        this.executor = Executors.newFixedThreadPool(WORKER_THREADS, task -> {
            Thread thread = new Thread(task, "incident-worker-" + threadCount.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }

    // Returns the rows that could not be loaded
    public List<String> loadIncidents() throws DataFileException {
        List<String> problems = new ArrayList<>();
        for (RescueIncident incident : fileManager.loadAll()) {
            try {
                addIncident(incident);
                updateIdCounter(incident.getIncidentId());
            } catch (DuplicateIncidentException e) {
                problems.add(e.getMessage());
            }
        }
        problems.addAll(0, fileManager.getLoadErrors());
        rebuildPendingQueue();
        ActivityLogger.info("Loaded " + incidents.size() + " incident(s)");
        problems.forEach(p -> ActivityLogger.warning("Skipped incident row: " + p));
        return problems;
    }

    // Links saved assignments back to their team objects
    public void restoreAssignments(Collection<RescueTeam> teams) {
        Map<String, RescueTeam> byId = teams.stream()
                .collect(Collectors.toMap(t -> t.getTeamId().toUpperCase(), t -> t));
        for (RescueIncident incident : incidents.values()) {
            String teamId = incident.getAssignedTeamId();
            if (teamId != null && incident.getStatus().isActive() && byId.containsKey(teamId.toUpperCase())) {
                byId.get(teamId.toUpperCase()).restoreIncident(incident);
            }
        }
        teams.forEach(RescueTeam::refreshStatus);
    }

    public String generateIncidentId() {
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

    public RescueIncident findById(String incidentId) throws IncidentNotFoundException {
        RescueIncident incident = incidentId == null ? null : incidents.get(incidentId.trim().toUpperCase());
        if (incident == null) {
            throw new IncidentNotFoundException("No incident found with ID '" + incidentId + "'.");
        }
        return incident;
    }

    public void assignTeam(String incidentId, RescueTeam team) throws RescueException {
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

    public void updateStatus(String incidentId, IncidentStatus newStatus) throws RescueException {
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

    // Highest priority first
    public List<RescueIncident> getPendingIncidents() {
        List<RescueIncident> pending = new ArrayList<>(pendingQueue);
        pending.sort(Comparator.naturalOrder());
        return pending;
    }

    public List<RescueIncident> getAllIncidents() {
        List<RescueIncident> all = new ArrayList<>(incidents.values());
        all.sort(Comparator.comparing(RescueIncident::getIncidentId));
        return all;
    }

    // Each incident is scored on a worker thread
    public List<String> assessPrioritiesConcurrently(List<RescueIncident> toAssess) throws InterruptedException {
        List<Callable<String>> tasks = new ArrayList<>();
        for (RescueIncident incident : toAssess) {
            tasks.add(() -> {
                priorityCalculator.assess(incident);
                ActivityLogger.info("Priority of " + incident.getIncidentId() + " recalculated - "
                        + incident.getPriorityLevel() + " (score " + incident.getPriorityScore() + ")");
                return String.format("[%s] %s -> %s (%d)", Thread.currentThread().getName(),
                        incident.getIncidentId(), incident.getPriorityLevel().getLabel(), incident.getPriorityScore());
            });
        }
        List<String> log = collectResults(executor.invokeAll(tasks));
        rebuildPendingQueue();
        try {
            saveIncidents();
        } catch (DataFileException e) {
            log.add("Warning: " + e.getMessage());
        }
        return log;
    }

    // Each line of the batch file is validated and scored on a worker thread
    public List<String> processIncomingReports(String batchFile) throws DataFileException, InterruptedException {
        List<String> lines = fileManager.readDataLines(batchFile);
        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            int rowNumber = i + 1;
            tasks.add(() -> processReportLine(line, rowNumber));
        }
        List<String> log = collectResults(executor.invokeAll(tasks));
        saveIncidents();
        return log;
    }

    private String processReportLine(String line, int rowNumber) {
        String thread = Thread.currentThread().getName();
        try {
            RescueIncident incident = fileManager.parseIncomingReport(line, this::generateIncidentId);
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

    private List<String> collectResults(List<Future<String>> futures) throws InterruptedException {
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            try {
                results.add(future.get());
            } catch (ExecutionException e) {
                results.add("Task failed: " + e.getCause().getMessage());
            }
        }
        return results;
    }

    public String generateReport() {
        List<RescueIncident> all = getAllIncidents();
        List<RescueIncident> pending = getPendingIncidents();
        List<RescueIncident> active = all.stream().filter(i -> i.getStatus().isActive()).collect(Collectors.toList());
        List<RescueIncident> completed = all.stream().filter(i -> i.getStatus().isCompleted()).collect(Collectors.toList());

        StringBuilder report = new StringBuilder();
        report.append("URBAN WILDLIFE RESCUE - INCIDENT REPORT\n");
        report.append("Generated: ").append(LocalDateTime.now().format(DISPLAY_TIME)).append("\n");
        report.append("=".repeat(90)).append("\n");
        report.append(String.format("Total incidents: %d | Pending: %d | Active: %d | Completed: %d%n",
                all.size(), pending.size(), active.size(), completed.size()));

        appendSection(report, "PENDING INCIDENTS (highest priority first)", pending);
        appendSection(report, "ACTIVE INCIDENTS", active);
        appendSection(report, "COMPLETED INCIDENTS (rescued or closed)", completed);
        return report.toString();
    }

    private void appendSection(StringBuilder report, String title, List<RescueIncident> list) {
        report.append("\n").append(title).append("\n").append("-".repeat(90)).append("\n");
        if (list.isEmpty()) {
            report.append("None\n");
            return;
        }
        report.append(String.format("%-9s %-9s %-5s %-22s %-28s %-6s %s%n",
                "ID", "Priority", "Score", "Animal", "Location", "Team", "Reported"));
        for (RescueIncident i : list) {
            report.append(String.format("%-9s %-9s %-5d %-22s %-28s %-6s %s%n",
                    i.getIncidentId(), i.getPriorityLevel().getLabel(), i.getPriorityScore(),
                    shorten(i.getAnimal().getSpecies() + " (" + i.getAnimal().getCategory().getLabel() + ")", 22),
                    shorten(i.getLocation(), 28),
                    i.getAssignedTeamId() == null ? "-" : i.getAssignedTeamId(),
                    i.getReportedAt().format(DISPLAY_TIME)));
        }
    }

    public String saveReport(String report) throws DataFileException {
        String fileName = "rescue_report_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        String path = fileManager.saveReport(report, fileName);
        ActivityLogger.info("Report saved to " + path);
        return path;
    }

    public void shutdown() {
        ActivityLogger.info("System closed");
        executor.shutdown();
        try {
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void addIncident(RescueIncident incident) throws DuplicateIncidentException {
        String key = incident.getIncidentId().toUpperCase();
        if (incidents.putIfAbsent(key, incident) != null) {
            throw new DuplicateIncidentException("Duplicate incident ID " + incident.getIncidentId() + ".");
        }
        if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
            pendingQueue.add(incident);
        }
    }

    // Scores may have changed so the queue order must be rebuilt
    private void rebuildPendingQueue() {
        pendingQueue.clear();
        incidents.values().stream()
                .filter(i -> i.getStatus() == IncidentStatus.PENDING_ASSIGNMENT)
                .forEach(pendingQueue::add);
    }

    private void updateIdCounter(String incidentId) {
        if (incidentId.matches("INC-\\d+")) {
            int number = Integer.parseInt(incidentId.substring(4));
            idCounter.accumulateAndGet(number, Math::max);
        }
    }

    private synchronized void saveIncidents() throws DataFileException {
        fileManager.saveAll(getAllIncidents());
    }

    private static String shorten(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
