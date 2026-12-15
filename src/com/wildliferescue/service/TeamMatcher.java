package com.wildliferescue.service;

import com.wildliferescue.model.RescueIncident;
import com.wildliferescue.model.RescueTeam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TeamMatcher {

    // Suitable teams, same zone first and then least busy
    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams) {
        List<RescueTeam> sameZone = new ArrayList<>();
        List<RescueTeam> otherZones = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (isSuitable(team, incident)) {
                if (team.isBasedIn(incident.getZone())) {
                    sameZone.add(team);
                } else {
                    otherZones.add(team);
                }
            }
        }
        // RescueTeam implements Comparable, so sort() orders by workload
        Collections.sort(sameZone);
        Collections.sort(otherZones);
        sameZone.addAll(otherZones);
        return sameZone;
    }

    // One thread per pending incident; each thread fills only its own slot of the results list
    public List<List<RescueTeam>> searchConcurrently(List<RescueIncident> pending, List<RescueTeam> teams)
            throws InterruptedException {
        List<List<RescueTeam>> results = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < pending.size(); i++) {
            results.add(null);
        }
        for (int i = 0; i < pending.size(); i++) {
            RescueIncident incident = pending.get(i);
            int slot = i;
            Thread thread = new Thread(() -> results.set(slot, findSuitableTeams(incident, teams)),
                    "team-search-" + (i + 1));
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        return results;
    }

    private boolean isSuitable(RescueTeam team, RescueIncident incident) {
        return team.isAvailable()
                && team.canHandle(incident.getAnimal().getCategory())
                && team.hasSkill(incident.getAnimal().getRequiredSkill())
                && team.hasEquipment(incident.getRequiredEquipment());
    }
}
