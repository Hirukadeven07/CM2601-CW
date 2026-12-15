package com.wildliferescue.service;

import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;
import com.wildliferescue.model.Zone;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

public class TeamMatcher {

    private static final int SEARCH_THREADS = 3;

    // Suitable teams, same zone first and then least busy
    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams) {
        List<RescueTeam> suitable = teams.stream()
                .filter(team -> isSuitable(team, incident))
                .collect(Collectors.toList());
        return rank(suitable, incident.getZone());
    }

    // One search task per pending incident
    public Map<RescueIncident, List<RescueTeam>> searchConcurrently(List<RescueIncident> pending,
                                                                    List<RescueTeam> teams)
            throws InterruptedException {
        Map<RescueIncident, Future<List<RescueTeam>>> tasks = new LinkedHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(SEARCH_THREADS);
        try {
            for (RescueIncident incident : pending) {
                tasks.put(incident, pool.submit(() -> findSuitableTeams(incident, teams)));
            }
            Map<RescueIncident, List<RescueTeam>> results = new LinkedHashMap<>();
            for (Map.Entry<RescueIncident, Future<List<RescueTeam>>> task : tasks.entrySet()) {
                try {
                    results.put(task.getKey(), task.getValue().get());
                } catch (ExecutionException e) {
                    results.put(task.getKey(), new ArrayList<>());
                }
            }
            return results;
        } finally {
            pool.shutdown();
        }
    }

    private boolean isSuitable(RescueTeam team, RescueIncident incident) {
        return team.isAvailable()
                && team.canHandle(incident.getAnimal().getCategory())
                && team.hasSkill(incident.getAnimal().getRequiredSkill())
                && team.hasEquipment(incident.getRequiredEquipment());
    }

    private List<RescueTeam> rank(List<RescueTeam> teams, Zone zone) {
        teams.sort(Comparator.comparing((RescueTeam team) -> !team.isBasedIn(zone))
                .thenComparingInt(RescueTeam::getCurrentWorkload)
                .thenComparing(RescueTeam::getTeamId));
        return teams;
    }
}
